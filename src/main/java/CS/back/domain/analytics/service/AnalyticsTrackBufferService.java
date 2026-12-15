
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
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsTrackBufferService {

    private final AnalyticsTrackBatchProcessor batchProcessor;

    @Value("${analytics.track.batch-size:100}")
    private int batchSize;

    @Value("${analytics.track.flush-ms:1000}")
    private long flushMs;

    @Value("${analytics.track.queue-capacity:10000}")
    private int queueCapacity;

    private BlockingQueue<AnalyticsTrackCommand> queue;

    private Thread worker;

    private volatile boolean accepting;

    private final Object admissionLock = new Object();

    /**
     * Analytics 전용 Worker 시작
     */
    @PostConstruct
    public void start() {
        if (batchSize <= 0 || flushMs <= 0 || queueCapacity <= 0) {
            throw new IllegalArgumentException(
                    "Invalid analytics buffer configuration"
            );
        }

        queue = new LinkedBlockingQueue<>(queueCapacity);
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
            if (!batch.isEmpty() || !queue.isEmpty()) {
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
     * DB 저장 실패 시 현재 배치를 유지하고 재시도한다.
     */
    private void processBatchWithRetry(
            List<AnalyticsTrackCommand> batch
    ) throws InterruptedException {

        while (!Thread.currentThread().isInterrupted()) {
            try {
                batchProcessor.processBatch(batch);
                return;

            } catch (RuntimeException ex) {
                log.warn(
                        "Analytics batch flush failed. batchSize={}, reason={}",
                        batch.size(),
                        ex.getMessage()
                );

                Thread.sleep(1000);
            }
        }

        throw new InterruptedException(
                "Analytics batch worker interrupted"
        );
    }

    /**
     * 서버 종료 시 신규 이벤트 적재를 중단하고
     * 남은 이벤트의 저장 완료를 기다린다.
     */
    @PreDestroy
    public void stop() {

        synchronized (admissionLock) {
            accepting = false;
        }

        if (worker == null) {
            return;
        }

        try {
            worker.join(15000);

            if (worker.isAlive()) {
                log.warn(
                        "Analytics worker shutdown timed out. pending={}",
                        queue.size()
                );

                worker.interrupt();
                worker.join(1000);
            }

        } catch (InterruptedException e) {
            worker.interrupt();
            Thread.currentThread().interrupt();
        }

        log.info(
                "Analytics worker shutdown requested. pending={}, alive={}",
                queue.size(),
                worker.isAlive()
        );
    }
}
