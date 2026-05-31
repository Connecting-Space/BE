package CS.back.domain.event.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.dashboard.service.DashboardService;
import CS.back.domain.event.dto.EventResponseDto;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 이벤트 상세·목록의 {@code cooldownViewCount}를 운영 대시보드 「총 방문자 수」와 동일한 analytics 세션 집계로 맞춥니다.
 * GET 응답은 읽기 전용 — 컬럼 저장은 {@link EventCooldownViewSyncScheduler} 배치 job이 담당합니다.
 */
@Service
@RequiredArgsConstructor
public class EventCooldownViewSyncService {

    private static final List<AnalyticsActionType> EVENT_VIEW_ACTIONS =
            List.of(
                    AnalyticsActionType.EVENT_VIEW,
                    AnalyticsActionType.BOOTH_VIEW,
                    AnalyticsActionType.BOARD_VIEW);

    private final AnalyticsLogRepository analyticsLogRepository;
    private final DashboardService dashboardService;

    public void enrichEventResponseDto(EventResponseDto dto, Long storedCount, Boolean backfilled) {
        if (dto == null || dto.getId() == null) {
            return;
        }
        dto.setCooldownViewCount(resolveCooldownViewCount(dto.getId(), storedCount, backfilled));
    }

    public void enrichEventResponseDtos(
            List<EventResponseDto> dtos,
            Map<Long, Long> storedCountsByEventId,
            Map<Long, Boolean> backfilledByEventId) {
        if (dtos == null || dtos.isEmpty()) {
            return;
        }
        List<Long> candidates = new ArrayList<>();
        for (EventResponseDto dto : dtos) {
            if (dto.getId() == null) {
                continue;
            }
            if (Boolean.TRUE.equals(backfilledByEventId != null ? backfilledByEventId.get(dto.getId()) : null)) {
                Long stored = storedCountsByEventId != null ? storedCountsByEventId.get(dto.getId()) : null;
                if (stored == null) {
                    stored = dto.getCooldownViewCount();
                }
                dto.setCooldownViewCount(stored != null ? stored : 0L);
                continue;
            }
            candidates.add(dto.getId());
        }
        if (candidates.isEmpty()) {
            return;
        }
        List<Long> eventIds =
                analyticsLogRepository.findEventIdsWithViewLogsAmong(candidates, EVENT_VIEW_ACTIONS);
        if (eventIds.isEmpty()) {
            return;
        }
        Map<Long, Long> sessionCounts = dashboardService.countCooldownAppliedEventViewsByEventIds(eventIds);
        Set<Long> syncedIds = new HashSet<>(eventIds);
        for (EventResponseDto dto : dtos) {
            if (dto.getId() == null || !syncedIds.contains(dto.getId())) {
                continue;
            }
            dto.setCooldownViewCount(sessionCounts.getOrDefault(dto.getId(), 0L));
        }
    }

    private long resolveCooldownViewCount(Long eventId, Long storedCount, Boolean backfilled) {
        if (eventId == null) {
            return 0L;
        }
        if (Boolean.TRUE.equals(backfilled)) {
            return storedCount != null ? storedCount : 0L;
        }
        if (!hasViewLogs(eventId)) {
            return storedCount != null ? storedCount : 0L;
        }
        return dashboardService.countCooldownAppliedEventViews(eventId);
    }

    private boolean hasViewLogs(Long eventId) {
        return !analyticsLogRepository
                .findEventIdsWithViewLogsAmong(List.of(eventId), EVENT_VIEW_ACTIONS)
                .isEmpty();
    }
}
