package CS.back.domain.analytics.service;

import CS.back.domain.analytics.dto.AnalyticsTrackCommand;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** analytics track POST를 즉시 DB에 쓰지 않고 큐에 모아 배치 insert */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsTrackBufferService {

    private final AnalyticsTrackBatchProcessor batchProcessor;
    private final ConcurrentLinkedQueue<AnalyticsTrackCommand> queue = new ConcurrentLinkedQueue<>();

    @Value("${analytics.track.batch-size:100}")
    private int batchSize;

    public void enqueue(AnalyticsTrackCommand command) {
        if (command == null) {
            return;
        }
        queue.offer(command);
        if (queue.size() >= batchSize) {
            flush();
        }
    }

    @Scheduled(fixedDelayString = "${analytics.track.flush-ms:1000}")
    public void scheduledFlush() {
        flush();
    }

    private synchronized void flush() {
        if (queue.isEmpty()) {
            return;
        }

        List<AnalyticsTrackCommand> batch = new ArrayList<>(batchSize);
        AnalyticsTrackCommand command;
        while (batch.size() < batchSize && (command = queue.poll()) != null) {
            batch.add(command);
        }
        if (batch.isEmpty()) {
            return;
        }

        try {
            batchProcessor.processBatch(batch);
        } catch (RuntimeException ex) {
            log.warn("Analytics track batch flush failed ({} rows): {}", batch.size(), ex.getMessage());
            queue.addAll(batch);
        }
    }
}
