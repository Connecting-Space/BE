package CS.back.domain.event.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.dashboard.service.DashboardService;
import CS.back.domain.event.repository.EventRepository;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** analytics 로그 기준 event.cooldown_view_count 컬럼을 주기적으로 동기화 (GET lazy backfill 대체) */
@Slf4j
@Component
@Profile("!qa-mutation")
@RequiredArgsConstructor
public class EventCooldownViewSyncScheduler {

    private static final int BATCH_SIZE = 200;
    private static final List<AnalyticsActionType> EVENT_VIEW_ACTIONS =
            List.of(
                    AnalyticsActionType.EVENT_VIEW,
                    AnalyticsActionType.BOOTH_VIEW,
                    AnalyticsActionType.BOARD_VIEW);

    private final EventRepository eventRepository;
    private final DashboardService dashboardService;
    private final EventCooldownViewCountWriter cooldownViewCountWriter;

    @Scheduled(cron = "0 */15 * * * *", zone = "Asia/Seoul")
    public void syncCooldownViewCounts() {
        syncBatch();
    }

    /** 스케줄러·기동 시 1회 호출 */
    public void syncBatch() {
        List<Long> eventIds =
                eventRepository.findEventIdsNeedingCooldownViewSync(
                        EVENT_VIEW_ACTIONS, PageRequest.of(0, BATCH_SIZE));
        if (eventIds.isEmpty()) {
            return;
        }

        Map<Long, Long> counts = dashboardService.countCooldownAppliedEventViewsByEventIds(eventIds);
        cooldownViewCountWriter.persistCountsSafely(counts);
        log.info("EventCooldownViewSyncScheduler synced {} events", eventIds.size());
    }

    @EventListener(ApplicationReadyEvent.class)
    public void syncOnStartup() {
        syncBatch();
    }
}
