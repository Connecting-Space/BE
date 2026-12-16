package CS.back.domain.event.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.analytics.service.AnalyticsSessionAggregator;
import CS.back.domain.event.repository.EventRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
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

    private static final Pattern BATCH_ACTOR_KEY =
            Pattern.compile("(M:[0-9]+|G:[0-9a-f]{64}|V:[a-z0-9-]+)");

    private final AnalyticsLogRepository analyticsLogRepository;
    private final EventRepository eventRepository;
    private final AnalyticsSessionAggregator sessionAggregator;

    // 기존 단건 처리 방식 유지
    @Transactional
    public void recordEventViewIfNewSession(AnalyticsLog newLog) {
        if (isNewEventSession(newLog)) {
            eventRepository.incrementCooldownViewCount(
                    newLog.getEventId()
            );
        }
    }

    // 기존 개별 SELECT 방식 유지
    @Transactional
    public boolean isNewEventSession(AnalyticsLog newLog) {

        if (!isEligible(newLog)) {
            return false;
        }

        LocalDateTime since = newLog.getCreatedAt()
                .minusMinutes(
                        AnalyticsSessionAggregator.VISITOR_SESSION_TIMEOUT_MINUTES
                );

        List<AnalyticsLog> window =
                analyticsLogRepository.findViewLogsByEventActorSince(
                        newLog.getEventId(),
                        newLog.getActorKey(),
                        EVENT_VIEW_ACTIONS,
                        since
                );

        return isNewSessionFromWindow(newLog, window);
    }

    @Transactional
    public Map<Long, Integer> countNewEventSessions(
            List<AnalyticsLog> logs
    ) {

        Map<Long, Integer> result = new LinkedHashMap<>();

        if (logs == null || logs.isEmpty()) {
            return result;
        }

        // 1. 이벤트 ID별 배치 로그 분류
        Map<Long, List<AnalyticsLog>> logsByEvent =
                new LinkedHashMap<>();

        for (AnalyticsLog log : logs) {

            if (!isEligible(log)) {
                continue;
            }

            logsByEvent
                    .computeIfAbsent(
                            log.getEventId(),
                            key -> new ArrayList<>()
                    )
                    .add(log);
        }

        // 2. 이벤트별 세션 증가량 계산
        for (Map.Entry<Long, List<AnalyticsLog>> entry
                : logsByEvent.entrySet()) {

            Long eventId = entry.getKey();
            List<AnalyticsLog> eventLogs = entry.getValue();

            // 현재 배치의 방문자 식별자 수집
            Set<String> actorKeys = eventLogs.stream()
                    .map(AnalyticsLog::getActorKey)
                    .collect(Collectors.toSet());

            // 현재 배치에 포함된 로그 ID 수집
            Set<Long> batchLogIds = eventLogs.stream()
                    .map(AnalyticsLog::getId)
                    .collect(Collectors.toSet());

            List<AnalyticsLog> window =
                    analyticsLogRepository.findViewLogsByEventActors(
                            eventId,
                            actorKeys,
                            EVENT_VIEW_ACTIONS
                    );

            // Java의 actorKey 비교 기준으로 조회 대상 제한
            List<AnalyticsLog> after = window.stream()
                    .filter(log ->
                            actorKeys.contains(log.getActorKey())
                    )
                    .toList();

            // 4. 현재 배치 전체를 제외한 기존 기록
            List<AnalyticsLog> before = after.stream()
                    .filter(log ->
                            !batchLogIds.contains(log.getId())
                    )
                    .toList();

            // 5. 배치 추가 전후의 세션 수 비교
            long sessionsBefore =
                    sessionAggregator.countVisitorSessions(before);

            long sessionsAfter =
                    sessionAggregator.countVisitorSessions(after);

            long delta = sessionsAfter - sessionsBefore;

            // 6. 신규 세션 증가량 반환
            if (delta > 0) {
                result.put(
                        eventId,
                        Math.toIntExact(delta)
                );
            }
        }

        return result;
    }

    // 기존 개별 조회 방식으로 신규 세션 증가량 계산
    private void countIndividually(
            List<AnalyticsLog> logs,
            Map<Long, Integer> result
    ) {
        for (AnalyticsLog log : logs) {
            if (isNewEventSession(log)) {
                result.merge(
                        log.getEventId(),
                        1,
                        Integer::sum
                );
            }
        }
    }

    // 세션 판단 대상 여부 검증
    private boolean isEligible(AnalyticsLog log) {

        return log != null
                && log.getEventId() != null
                && log.getCreatedAt() != null
                && isEventViewAction(log.getActionType())
                && log.getActorKey() != null
                && !log.getActorKey().isBlank();
    }

    // 기존 세션 판단 알고리즘 재사용
    private boolean isNewSessionFromWindow(
            AnalyticsLog newLog,
            List<AnalyticsLog> window
    ) {

        List<AnalyticsLog> before = window.stream()
                .filter(log -> !newLog.getId().equals(log.getId()))
                .toList();

        long sessionsBefore =
                sessionAggregator.countVisitorSessions(before);

        List<AnalyticsLog> withNew = new ArrayList<>(before);

        withNew.add(newLog);

        long sessionsAfter =
                sessionAggregator.countVisitorSessions(withNew);

        return sessionsAfter > sessionsBefore;
    }

    private boolean isEventViewAction(
            AnalyticsActionType actionType
    ) {
        return actionType != null
                && EVENT_VIEW_ACTIONS.contains(actionType);
    }
}