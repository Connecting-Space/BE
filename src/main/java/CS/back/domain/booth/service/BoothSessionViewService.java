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

/** BOOTH_VIEW analytics 저장 시 세션 카운트를 booth.cooldown_view_count에 증분 반영 */
@Service
@RequiredArgsConstructor
public class BoothSessionViewService {

    private final AnalyticsLogRepository analyticsLogRepository;
    private final BoothRepository boothRepository;
    private final AnalyticsSessionAggregator sessionAggregator;

    @Transactional
    public void recordBoothViewIfNewSession(AnalyticsLog newLog) {
        if (newLog == null
                || newLog.getActionType() != AnalyticsActionType.BOOTH_VIEW
                || newLog.getBoothId() == null
                || newLog.getCreatedAt() == null) {
            return;
        }

        String actorKey = newLog.getActorKey();
        if (actorKey == null || actorKey.isBlank()) {
            return;
        }

        LocalDateTime since =
                newLog.getCreatedAt().minusMinutes(AnalyticsSessionAggregator.VISITOR_SESSION_TIMEOUT_MINUTES);
        List<AnalyticsLog> window =
                new ArrayList<>(
                        analyticsLogRepository.findViewLogsByBoothActorSince(
                                newLog.getBoothId(), actorKey, AnalyticsActionType.BOOTH_VIEW, since));

        List<AnalyticsLog> before =
                window.stream().filter(log -> !newLog.getId().equals(log.getId())).toList();
        long sessionsBefore = sessionAggregator.countVisitorSessions(before);

        List<AnalyticsLog> withNew = new ArrayList<>(before);
        withNew.add(newLog);
        long sessionsAfter = sessionAggregator.countVisitorSessions(withNew);

        if (sessionsAfter > sessionsBefore) {
            boothRepository.incrementCooldownViewCount(newLog.getBoothId());
        }
    }
}
