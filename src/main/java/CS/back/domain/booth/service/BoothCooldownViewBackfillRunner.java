package CS.back.domain.booth.service;

import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.dashboard.service.DashboardService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 일회성: {@code --backfill.booth-session-views=true} 로 기존 analytics 로그 기준 세션 조회수를 booth 컬럼에 반영.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "backfill.booth-session-views", havingValue = "true")
@RequiredArgsConstructor
public class BoothCooldownViewBackfillRunner implements ApplicationRunner {

    private final BoothRepository boothRepository;
    private final DashboardService dashboardService;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Long> boothIds = boothRepository.findAllBoothIds();
        log.info("Backfilling cooldown_view_count for {} booths…", boothIds.size());
        int updated = 0;
        for (Long boothId : boothIds) {
            if (boothId == null) {
                continue;
            }
            long count = dashboardService.countCooldownAppliedBoothViews(boothId);
            boothRepository.setCooldownViewCount(boothId, count);
            updated++;
            if (updated % 25 == 0) {
                log.info("Backfill progress: {}/{}", updated, boothIds.size());
            }
        }
        log.info("Backfill complete: {} booths updated", updated);
    }
}
