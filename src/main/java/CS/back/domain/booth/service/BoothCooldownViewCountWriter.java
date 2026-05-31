package CS.back.domain.booth.service;

import CS.back.domain.booth.repository.BoothRepository;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** cooldown_view_count 저장 — {@link BoothCooldownViewSyncScheduler} 배치 job 전용 (GET 경로에서는 사용하지 않음) */
@Slf4j
@Service
@RequiredArgsConstructor
public class BoothCooldownViewCountWriter {

    private final BoothRepository boothRepository;
    private final PlatformTransactionManager transactionManager;

    public void persistCountsSafely(Map<Long, Long> countsByBoothId) {
        if (countsByBoothId == null || countsByBoothId.isEmpty()) {
            return;
        }
        try {
            writeTemplate().executeWithoutResult(status -> {
                for (Map.Entry<Long, Long> entry : countsByBoothId.entrySet()) {
                    if (entry.getKey() == null) {
                        continue;
                    }
                    long count = entry.getValue() != null ? entry.getValue() : 0L;
                    boothRepository.setCooldownViewCount(entry.getKey(), count);
                }
            });
        } catch (RuntimeException ex) {
            log.warn("cooldown_view_count persist skipped: {}", ex.getMessage());
        }
    }

    public void persistCountSafely(Long boothId, long count) {
        if (boothId == null) {
            return;
        }
        try {
            writeTemplate()
                    .executeWithoutResult(
                            status -> boothRepository.setCooldownViewCount(boothId, count));
        } catch (RuntimeException ex) {
            log.warn("cooldown_view_count persist skipped for booth {}: {}", boothId, ex.getMessage());
        }
    }

    private TransactionTemplate writeTemplate() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.setReadOnly(false);
        return template;
    }
}
