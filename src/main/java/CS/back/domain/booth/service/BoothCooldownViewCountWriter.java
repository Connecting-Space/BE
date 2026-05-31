package CS.back.domain.booth.service;

import CS.back.domain.booth.repository.BoothRepository;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** readOnly GET 트랜잭션과 분리된 cooldown_view_count 저장 전용 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BoothCooldownViewCountWriter {

    private final BoothRepository boothRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = false)
    public void persistCount(Long boothId, long count) {
        if (boothId == null) {
            return;
        }
        boothRepository.setCooldownViewCount(boothId, count);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = false)
    public void persistCounts(Map<Long, Long> countsByBoothId) {
        if (countsByBoothId == null || countsByBoothId.isEmpty()) {
            return;
        }
        for (Map.Entry<Long, Long> entry : countsByBoothId.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            long count = entry.getValue() != null ? entry.getValue() : 0L;
            boothRepository.setCooldownViewCount(entry.getKey(), count);
        }
    }

    /** 목록 GET 실패 방지 — 저장 실패 시에도 조회수는 응답에 포함됨 */
    public void persistCountsSafely(Map<Long, Long> countsByBoothId) {
        try {
            persistCounts(countsByBoothId);
        } catch (RuntimeException ex) {
            log.warn("cooldown_view_count persist skipped: {}", ex.getMessage());
        }
    }

    public void persistCountSafely(Long boothId, long count) {
        try {
            persistCount(boothId, count);
        } catch (RuntimeException ex) {
            log.warn("cooldown_view_count persist skipped for booth {}: {}", boothId, ex.getMessage());
        }
    }
}
