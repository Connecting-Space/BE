package CS.back.domain.booth.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.dashboard.service.DashboardService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** analytics 로그 기준 cooldown_view_count 컬럼을 주기적으로 동기화 (GET lazy backfill 대체) */
@Slf4j
@Component
@RequiredArgsConstructor
public class BoothCooldownViewSyncScheduler {

    private static final int BATCH_SIZE = 200;

    private final BoothRepository boothRepository;
    private final DashboardService dashboardService;
    private final BoothCooldownViewCountWriter cooldownViewCountWriter;

    @Scheduled(cron = "0 */15 * * * *", zone = "Asia/Seoul")
    public void syncCooldownViewCounts() {
        List<Long> boothIds =
                boothRepository.findBoothIdsNeedingCooldownViewSync(
                        AnalyticsActionType.BOOTH_VIEW, PageRequest.of(0, BATCH_SIZE));
        if (boothIds.isEmpty()) {
            return;
        }

        Map<Long, Long> counts = dashboardService.countCooldownAppliedBoothViewsByBoothIds(boothIds);
        cooldownViewCountWriter.persistCountsSafely(counts);
        log.info("BoothCooldownViewSyncScheduler synced {} booths", boothIds.size());
    }
}
