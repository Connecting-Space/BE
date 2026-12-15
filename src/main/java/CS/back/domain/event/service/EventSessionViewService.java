package CS.back.domain.event.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.analytics.service.AnalyticsSessionAggregator;
import CS.back.domain.event.repository.EventRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EventSessionViewService {

    private static final List<AnalyticsActionType> EVENT_VIEW_ACTIONS =
            List.of(
                    AnalyticsActionType.EVENT_VIEW,
                    AnalyticsActionType.BOOTH_VIEW,
                    AnalyticsActionType.BOARD_VIEW
            );

    private final AnalyticsLogRepository analyticsLogRepository;
    private final EventRepository eventRepository;
    private final AnalyticsSessionAggregator sessionAggregator;

    @Transactional
    public void recordEventViewIfNewSession(AnalyticsLog newLog) {
        if (isNewEventSession(newLog)) {
            eventRepository.incrementCooldownViewCount(newLog.getEventId());
        }
    }

    @Transactional
    public boolean isNewEventSession(AnalyticsLog newLog) {
        if (newLog == null
                || newLog.getEventId() == null
                || newLog.getCreatedAt() == null
                || !isEventViewAction(newLog.getActionType())) {
            return false;
        }

        String actorKey = newLog.getActorKey();

        if (actorKey == null || actorKey.isBlank()) {
            return false;
        }

        LocalDateTime since = newLog.getCreatedAt()
                .minusMinutes(
                        AnalyticsSessionAggregator.VISITOR_SESSION_TIMEOUT_MINUTES
                );

        List<AnalyticsLog> window = new ArrayList<>(
                analyticsLogRepository.findViewLogsByEventActorSince(
                        newLog.getEventId(),
                        actorKey,
                        EVENT_VIEW_ACTIONS,
                        since
                )
        );

        List<AnalyticsLog> before = window.stream()
                .filter(log -> !newLog.getId().equals(log.getId()))
                .toList();

        long sessionsBefore = sessionAggregator.countVisitorSessions(before);

        List<AnalyticsLog> withNew = new ArrayList<>(before);
        withNew.add(newLog);

        long sessionsAfter = sessionAggregator.countVisitorSessions(withNew);

        return sessionsAfter > sessionsBefore;
    }

    private boolean isEventViewAction(AnalyticsActionType actionType) {
        return actionType != null && EVENT_VIEW_ACTIONS.contains(actionType);
    }
}