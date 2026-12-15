package CS.back.domain.booth.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.analytics.service.AnalyticsSessionAggregator;
import CS.back.domain.booth.repository.BoothRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BoothSessionViewService {

    private final AnalyticsLogRepository analyticsLogRepository;
    private final BoothRepository boothRepository;
    private final AnalyticsSessionAggregator sessionAggregator;

    @Transactional
    public void recordBoothViewIfNewSession(AnalyticsLog newLog) {
        if (isNewBoothSession(newLog)) {
            boothRepository.incrementCooldownViewCount(newLog.getBoothId());
        }
    }

    @Transactional
    public boolean isNewBoothSession(AnalyticsLog newLog) {
        if (newLog == null
                || newLog.getActionType() != AnalyticsActionType.BOOTH_VIEW
                || newLog.getBoothId() == null
                || newLog.getCreatedAt() == null) {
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
                analyticsLogRepository.findViewLogsByBoothActorSince(
                        newLog.getBoothId(),
                        actorKey,
                        AnalyticsActionType.BOOTH_VIEW,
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
}