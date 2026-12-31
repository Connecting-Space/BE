package CS.back.domain.analytics.service;

import CS.back.domain.analytics.dto.AnalyticsTrackCommand;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsDeviceType;
import CS.back.global.exception.ApiException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Timeout(35)
class AnalyticsTrackBufferServiceTest {

    private final AnalyticsTrackBatchProcessor processor = mock(AnalyticsTrackBatchProcessor.class);
    private final AnalyticsDeadLetterStore deadLetters = mock(AnalyticsDeadLetterStore.class);
    private final AnalyticsTrackBufferService service = new AnalyticsTrackBufferService(processor, deadLetters);

    @AfterEach
    void stopWorker() {
        service.stop();
    }

    @Test
    void transientFailureIsRetriedWithoutReplacingOriginalTimestamp() throws Exception {
        configure(1, 10, 3);
        AnalyticsTrackCommand command = command("V:retry");
        List<AnalyticsTrackCommand> attempts = new ArrayList<>();
        CountDownLatch saved = new CountDownLatch(1);
        doAnswer(call -> {
            attempts.add(((List<AnalyticsTrackCommand>) call.getArgument(0)).getFirst());
            if (attempts.size() < 3) {
                throw new TransientDataAccessResourceException("temporary");
            }
            saved.countDown();
            return null;
        }).when(processor).processBatch(anyList());
        service.start();
        service.enqueue(command);
        assertTrue(saved.await(5, TimeUnit.SECONDS));
        service.stop();
        assertEquals(3, attempts.size());
        attempts.forEach(attempt -> assertSame(command, attempt));
        verifyNoInteractions(deadLetters);
    }

    @Test
    void permanentDataFailureIsQuarantinedOnceAndNextEventIsProcessed() throws Exception {
        assertPoisonBatchDoesNotBlockPipeline(new DataIntegrityViolationException("invalid"), 1);
    }

    @Test
    void unknownRuntimeFailureIsBoundedAndNextEventIsProcessed() throws Exception {
        assertPoisonBatchDoesNotBlockPipeline(new IllegalStateException("invalid"), 3);
    }

    private void assertPoisonBatchDoesNotBlockPipeline(RuntimeException failure, int expectedAttempts)
            throws Exception {
        configure(1, 10, 3);
        AtomicInteger badAttempts = new AtomicInteger();
        CountDownLatch healthySaved = new CountDownLatch(1);
        when(deadLetters.store(anyList(), same(failure), anyInt())).thenReturn(Path.of("failed.json"));
        doAnswer(call -> {
            List<AnalyticsTrackCommand> batch = call.getArgument(0);
            if (batch.getFirst().actorKey().equals("V:bad")) {
                badAttempts.incrementAndGet();
                throw failure;
            }
            healthySaved.countDown();
            return null;
        }).when(processor).processBatch(anyList());
        service.start();
        AnalyticsTrackCommand bad = command("V:bad");
        service.enqueue(bad);
        service.enqueue(command("V:good"));
        assertTrue(healthySaved.await(5, TimeUnit.SECONDS));
        service.stop();
        assertEquals(expectedAttempts, badAttempts.get());
        verify(deadLetters).store(eq(List.of(bad)), same(failure), eq(expectedAttempts));
    }

    @Test
    void fullQueueIsDrainedAndNewAdmissionIsRejectedDuringShutdown() throws Exception {
        configure(100, 10000, 3);
        CountDownLatch processing = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger savedCount = new AtomicInteger();
        doAnswer(call -> {
            List<AnalyticsTrackCommand> batch = call.getArgument(0);
            processing.countDown();
            assertTrue(release.await(10, TimeUnit.SECONDS));
            savedCount.addAndGet(batch.size());
            return null;
        }).when(processor).processBatch(anyList());
        service.start();
        AnalyticsTrackCommand event = command("V:queued");
        service.enqueue(event);
        assertTrue(processing.await(5, TimeUnit.SECONDS));
        for (int i = 0; i < 10000; i++) {
            service.enqueue(event);
        }
        Thread stopping = new Thread(service::stop);
        try {
            stopping.start();
            awaitAdmissionClosed();
            assertThrows(ApiException.class, () -> service.enqueue(event));
            release.countDown();
            stopping.join(10000);
            assertFalse(stopping.isAlive());
            assertEquals(10001, savedCount.get());
            verifyNoInteractions(deadLetters);
        } finally {
            release.countDown();
            stopping.join(10000);
        }
    }

    @Test
    void shutdownWaitsBeyondOldFifteenSecondDeadlineAndPreservesCallerInterrupt() throws Exception {
        configure(1, 10, 3);
        CountDownLatch processing = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean workerInterrupted = new AtomicBoolean();
        AtomicBoolean callerInterruptRestored = new AtomicBoolean();
        AtomicInteger savedCount = new AtomicInteger();
        doAnswer(call -> {
            processing.countDown();
            try {
                assertTrue(release.await(30, TimeUnit.SECONDS));
            } catch (InterruptedException ex) {
                workerInterrupted.set(true);
                throw ex;
            }
            savedCount.incrementAndGet();
            return null;
        }).when(processor).processBatch(anyList());
        service.start();
        service.enqueue(command("V:slow"));
        assertTrue(processing.await(5, TimeUnit.SECONDS));
        service.enqueue(command("V:pending"));
        Thread stopping = new Thread(() -> {
            service.stop();
            callerInterruptRestored.set(Thread.currentThread().isInterrupted());
        });
        try {
            stopping.start();
            awaitAdmissionClosed();
            // 기존 구현의 15초 제한을 실제로 넘겨 유실 회귀를 검증한다.
            Thread.sleep(16000);
            assertTrue(stopping.isAlive());
            assertFalse(workerInterrupted.get());
            stopping.interrupt();
            release.countDown();
            stopping.join(5000);
            assertFalse(stopping.isAlive());
            assertFalse(workerInterrupted.get());
            assertTrue(callerInterruptRestored.get());
            assertEquals(2, savedCount.get());
        } finally {
            release.countDown();
            stopping.join(5000);
        }
    }

    @Test
    void deadLetterStorageFailureStopsAdmissionUntilBatchIsSafelyStored() throws Exception {
        configure(1, 10, 1);
        CountDownLatch storageRetry = new CountDownLatch(1);
        CountDownLatch storageRecovered = new CountDownLatch(1);
        RuntimeException invalid = new IllegalArgumentException("invalid");
        doThrow(invalid).when(processor).processBatch(anyList());
        when(deadLetters.store(anyList(), same(invalid), eq(1)))
                .thenThrow(new UncheckedIOException(new IOException("disk unavailable")))
                .thenAnswer(call -> {
                    storageRetry.countDown();
                    assertTrue(storageRecovered.await(5, TimeUnit.SECONDS));
                    return Path.of("recovered.json");
                });
        service.start();
        AnalyticsTrackCommand event = command("V:stored-later");
        service.enqueue(event);
        try {
            assertTrue(storageRetry.await(5, TimeUnit.SECONDS));
            assertThrows(ApiException.class, () -> service.enqueue(event));
        } finally {
            storageRecovered.countDown();
        }
        service.stop();
        verify(processor).processBatch(anyList());
        verify(deadLetters, times(2)).store(eq(List.of(event)), same(invalid), eq(1));
    }

    @Test
    void invalidRetryConfigurationFailsBeforeStartingWorker() {
        configure(1, 10, 0);
        assertThrows(IllegalArgumentException.class, service::start);
    }

    private void configure(int batchSize, int queueCapacity, int maxAttempts) {
        ReflectionTestUtils.setField(service, "batchSize", batchSize);
        ReflectionTestUtils.setField(service, "flushMs", 5L);
        ReflectionTestUtils.setField(service, "queueCapacity", queueCapacity);
        ReflectionTestUtils.setField(service, "maxAttempts", maxAttempts);
        ReflectionTestUtils.setField(service, "retryDelayMs", 0L);
    }

    private void awaitAdmissionClosed() {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (Boolean.TRUE.equals(ReflectionTestUtils.getField(service, "accepting"))
                && System.nanoTime() < deadline) {
            Thread.yield();
        }
        assertEquals(false, ReflectionTestUtils.getField(service, "accepting"));
    }

    private AnalyticsTrackCommand command(String actor) {
        return new AnalyticsTrackCommand(1L, 1L, null, "visitor", actor,
                AnalyticsActionType.BOOTH_VIEW, null, null, AnalyticsDeviceType.DESKTOP,
                LocalDateTime.of(2026, 12, 31, 0, 0));
    }
}
