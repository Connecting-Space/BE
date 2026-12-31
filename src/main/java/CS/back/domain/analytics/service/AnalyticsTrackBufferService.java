
package CS.back.domain.analytics.service;

import CS.back.domain.analytics.dto.AnalyticsTrackCommand;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.NonTransientDataAccessException;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsTrackBufferService {

    private final AnalyticsTrackBatchProcessor batchProcessor;
    private final AnalyticsDeadLetterStore deadLetterStore;

    @Value("${analytics.track.batch-size:100}")
    private int batchSize;

    @Value("${analytics.track.flush-ms:1000}")
    private long flushMs;

    @Value("${analytics.track.queue-capacity:10000}")
    private int queueCapacity;

    @Value("${analytics.track.max-attempts:3}")
    private int maxAttempts;

    @Value("${analytics.track.retry-delay-ms:1000}")
    private long retryDelayMs;

    private BlockingQueue<AnalyticsTrackCommand> queue;

    private Thread worker;

    private volatile boolean accepting;

    private volatile boolean drained;

    private final Object admissionLock = new Object();

    /**
     * Analytics 전용 Worker 시작
     */
    @PostConstruct
    public void start() {
        if (batchSize <= 0 || flushMs <= 0 || queueCapacity <= 0
                || maxAttempts <= 0 || retryDelayMs < 0) {
            throw new IllegalArgumentException(
                    "Invalid analytics buffer configuration"
            );
        }

        queue = new LinkedBlockingQueue<>(queueCapacity);
        drained = false;
        accepting = true;

        worker = new Thread(
                this::runWorker,
                "analytics-batch-worker"
        );

        worker.setDaemon(true);
        worker.start();

        log.info(
                "Analytics worker started. batchSize={}, flushMs={}, capacity={}",
                batchSize, flushMs, queueCapacity
        );
    }

    /**
     * HTTP 요청 스레드는 큐 적재만 수행한다.
     */
    public void enqueue(AnalyticsTrackCommand command) {
        if (command == null) {
            return;
        }

        synchronized (admissionLock) {
            if (!accepting || !queue.offer(command)) {
                throw new ApiException(ErrorCode.ANALYTICS_QUEUE_FULL);
            }
        }
    }

    /**
     * 전용 Worker에서만 배치 처리를 수행한다.
     */
    private void runWorker() {
        List<AnalyticsTrackCommand> batch =
                new ArrayList<>(batchSize);

        try {
            while (!Thread.currentThread().isInterrupted()
                    && (accepting || !queue.isEmpty())) {

                AnalyticsTrackCommand first =
                        queue.poll(flushMs, TimeUnit.MILLISECONDS);

                if (first == null) {
                    continue;
                }

                batch.add(first);

                collectBatch(batch);

                processBatchWithRetry(batch);

                batch.clear();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            synchronized (admissionLock) {
                accepting = false;
            }
            drained = batch.isEmpty() && queue.isEmpty();
            if (!drained) {
                log.error(
                        "Analytics worker stopped with pending events. batch={}, queue={}",
                        batch.size(), queue.size()
                );
            }
        }
    }

    /**
     * 최대 batchSize만큼 이벤트를 수집한다.
     * 배치가 가득 차거나 대기 시간이 만료되면 처리한다.
     */
    private void collectBatch(
            List<AnalyticsTrackCommand> batch
    ) throws InterruptedException {

        long deadline = System.nanoTime()
                + TimeUnit.MILLISECONDS.toNanos(flushMs);

        while (batch.size() < batchSize) {

            queue.drainTo(
                    batch,
                    batchSize - batch.size()
            );

            if (batch.size() >= batchSize || !accepting) {
                break;
            }

            long remaining = deadline - System.nanoTime();

            if (remaining <= 0) {
                break;
            }

            AnalyticsTrackCommand command =
                    queue.poll(remaining, TimeUnit.NANOSECONDS);

            if (command == null) {
                break;
            }

            batch.add(command);
        }
    }

    /**
     * 일시적 실패만 한도 내 재시도하고, 영구 실패·한도 초과 배치는 격리한다.
     */
    private void processBatchWithRetry(
            List<AnalyticsTrackCommand> batch
    ) throws InterruptedException {

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                batchProcessor.processBatch(batch);
                return;

            } catch (RuntimeException ex) {
                log.warn(
                        "Analytics batch flush failed. batchSize={}, attempt={}, failureType={}",
                        batch.size(),
                        attempt,
                        ex.getClass().getSimpleName()
                );

                if (ex instanceof NonTransientDataAccessException
                        || ex instanceof IllegalArgumentException
                        || attempt == maxAttempts) {
                    quarantine(batch, ex, attempt);
                    return;
                }
                Thread.sleep(retryDelayMs);
            }
        }
    }

    private void quarantine(List<AnalyticsTrackCommand> batch, RuntimeException failure, int attempts)
            throws InterruptedException {
        List<AnalyticsTrackCommand> snapshot = List.copyOf(batch);
        while (true) {
            try {
                var path = deadLetterStore.store(snapshot, failure, attempts);
                log.error("Analytics batch quarantined. batchSize={}, file={}", batch.size(), path);
                return;
            } catch (RuntimeException storageFailure) {
                // DB와 격리 저장소가 모두 실패하면 접수를 차단하고 배치를 메모리에 유지한다.
                // 저장소 복구 전에는 성공적인 drain/종료로 처리하지 않는다.
                synchronized (admissionLock) {
                    accepting = false;
                }
                log.error("Analytics dead-letter storage unavailable; admission stopped. batchSize={}",
                        batch.size(), storageFailure);
                Thread.sleep(Math.max(1, retryDelayMs));
            }
        }
    }

    /**
     * 서버 종료 시 신규 이벤트 적재를 중단하고
     * 남은 이벤트가 DB 또는 격리 저장소에 반영될 때까지 기다린다.
     */
    @PreDestroy
    public void stop() {

        synchronized (admissionLock) {
            accepting = false;
        }

        if (worker == null) {
            return;
        }

        boolean interrupted = false;
        while (worker.isAlive()) {
            try {
                worker.join();
            } catch (InterruptedException e) {
                // 종료 호출자의 interrupt도 접수된 이벤트를 버리는 이유가 되지 않는다.
                interrupted = true;
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }

        if (!drained) {
            throw new IllegalStateException("Analytics worker stopped before accepted events were drained");
        }

        log.info(
                "Analytics worker drained and stopped. pending={}, alive={}",
                queue.size(),
                worker.isAlive()
        );
    }
}
