package CS.back.domain.event.service;

import CS.back.domain.dashboard.service.DashboardService;
import CS.back.domain.event.repository.EventRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 일회성: {@code --backfill.event-session-views=true} 로 기존 analytics 로그 기준 세션 조회수를 event 컬럼에 반영.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "backfill.event-session-views", havingValue = "true")
@RequiredArgsConstructor
public class EventCooldownViewBackfillRunner implements ApplicationRunner {

    private final EventRepository eventRepository;
    private final DashboardService dashboardService;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Long> eventIds = eventRepository.findAllEventIds();
        log.info("Backfilling event cooldown_view_count for {} events…", eventIds.size());
        int updated = 0;
        for (Long eventId : eventIds) {
            if (eventId == null) {
                continue;
            }
            long count = dashboardService.countCooldownAppliedEventViews(eventId);
            eventRepository.setCooldownViewCountBackfilled(eventId, count);
            updated++;
            if (updated % 25 == 0) {
                log.info("Event backfill progress: {}/{}", updated, eventIds.size());
            }
        }
        log.info("Event backfill complete: {} events updated", updated);
    }
}
