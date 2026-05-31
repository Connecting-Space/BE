package CS.back.domain.event.service;

import CS.back.domain.event.repository.EventRepository;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** cooldown_view_count 저장 — {@link EventCooldownViewSyncScheduler} 배치 job 전용 (GET 경로에서는 사용하지 않음) */
@Slf4j
@Service
@RequiredArgsConstructor
public class EventCooldownViewCountWriter {

    private final EventRepository eventRepository;
    private final PlatformTransactionManager transactionManager;

    public void persistCountsSafely(Map<Long, Long> countsByEventId) {
        if (countsByEventId == null || countsByEventId.isEmpty()) {
            return;
        }
        try {
            writeTemplate().executeWithoutResult(status -> {
                for (Map.Entry<Long, Long> entry : countsByEventId.entrySet()) {
                    if (entry.getKey() == null) {
                        continue;
                    }
                    long count = entry.getValue() != null ? entry.getValue() : 0L;
                    eventRepository.setCooldownViewCountBackfilled(entry.getKey(), count);
                }
            });
        } catch (RuntimeException ex) {
            log.warn("event cooldown_view_count persist skipped: {}", ex.getMessage());
        }
    }

    private TransactionTemplate writeTemplate() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.setReadOnly(false);
        return template;
    }
}
