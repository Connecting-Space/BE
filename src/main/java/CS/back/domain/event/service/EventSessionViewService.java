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

    // 신규: 배치 단위 세션 조회 및 증가량 계산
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

        // 2. 이벤트별 처리
        for (Map.Entry<Long, List<AnalyticsLog>> entry
                : logsByEvent.entrySet()) {

            Long eventId = entry.getKey();
            List<AnalyticsLog> eventLogs = entry.getValue();

            Set<String> actorKeys = eventLogs.stream()
                    .map(AnalyticsLog::getActorKey)
                    .collect(Collectors.toSet());

            // DB와 Java의 문자열 비교 차이에 대비
            if (actorKeys.stream().anyMatch(
                    key -> !BATCH_ACTOR_KEY.matcher(key).matches()
            )) {
                countIndividually(eventLogs, result);
                continue;
            }

            LocalDateTime since = eventLogs.stream()
                    .map(AnalyticsLog::getCreatedAt)
                    .min(LocalDateTime::compareTo)
                    .orElseThrow()
                    .minusMinutes(
                            AnalyticsSessionAggregator.VISITOR_SESSION_TIMEOUT_MINUTES
                    );

            // 3. 여러 방문자의 조회 기록을 한 번에 조회
            List<AnalyticsLog> window =
                    analyticsLogRepository.findViewLogsByEventActorsSince(
                            eventId,
                            actorKeys,
                            EVENT_VIEW_ACTIONS,
                            since
                    );

            // SQL 문자열 비교 결과가 Java의 키와 다르면
            // 기존 개별 조회 방식 사용
            if (window.stream().anyMatch(
                    log -> !actorKeys.contains(log.getActorKey())
            )) {
                countIndividually(eventLogs, result);
                continue;
            }

            // 4. 조회 기록을 방문자별로 분류
            Map<String, List<AnalyticsLog>> historyByActor =
                    new HashMap<>();

            for (AnalyticsLog log : window) {

                historyByActor
                        .computeIfAbsent(
                                log.getActorKey(),
                                key -> new ArrayList<>()
                        )
                        .add(log);
            }

            // 5. 메모리에서 신규 세션 여부 판단
            for (AnalyticsLog log : eventLogs) {

                LocalDateTime actorSince = log.getCreatedAt()
                        .minusMinutes(
                                AnalyticsSessionAggregator
                                        .VISITOR_SESSION_TIMEOUT_MINUTES
                        );

                List<AnalyticsLog> actorHistory =
                        historyByActor.getOrDefault(
                                log.getActorKey(),
                                List.of()
                        );

                // 시간 정밀도 차이가 영향을 줄 수 있는
                // 경계값에서는 기존 조회 방식 사용
                boolean nearBoundary = actorHistory.stream()
                        .anyMatch(history ->
                                !history.getCreatedAt().isBefore(
                                        actorSince.minusNanos(1000)
                                )
                                        && !history.getCreatedAt().isAfter(
                                        actorSince.plusNanos(1000)
                                )
                        );

                boolean newSession;

                if (nearBoundary) {
                    newSession = isNewEventSession(log);
                } else {

                    List<AnalyticsLog> actorWindow =
                            actorHistory.stream()
                                    .filter(history ->
                                            !history.getCreatedAt()
                                                    .isBefore(actorSince)
                                    )
                                    .toList();

                    newSession = isNewSessionFromWindow(
                            log,
                            actorWindow
                    );
                }

                if (newSession) {
                    result.merge(eventId, 1, Integer::sum);
                }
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