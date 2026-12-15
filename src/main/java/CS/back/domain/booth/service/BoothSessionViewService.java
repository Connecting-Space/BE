package CS.back.domain.booth.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.analytics.service.AnalyticsSessionAggregator;
import CS.back.domain.booth.repository.BoothRepository;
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
public class BoothSessionViewService {

    private final AnalyticsLogRepository analyticsLogRepository;
    private final BoothRepository boothRepository;
    private final AnalyticsSessionAggregator sessionAggregator;

    private static final Pattern BATCH_ACTOR_KEY =
            Pattern.compile("(M:[0-9]+|G:[0-9a-f]{64}|V:[a-z0-9-]+)");

    // 기존 단건 처리 방식 유지
    @Transactional
    public void recordBoothViewIfNewSession(AnalyticsLog newLog) {
        if (isNewBoothSession(newLog)) {
            boothRepository.incrementCooldownViewCount(newLog.getBoothId());
        }
    }

    // 기존 개별 SELECT 방식 유지
    @Transactional
    public boolean isNewBoothSession(AnalyticsLog newLog) {

        if (!isEligible(newLog)) {
            return false;
        }

        LocalDateTime since = newLog.getCreatedAt()
                .minusMinutes(
                        AnalyticsSessionAggregator.VISITOR_SESSION_TIMEOUT_MINUTES
                );

        List<AnalyticsLog> window =
                analyticsLogRepository.findViewLogsByBoothActorSince(
                        newLog.getBoothId(),
                        newLog.getActorKey(),
                        AnalyticsActionType.BOOTH_VIEW,
                        since
                );

        return isNewSessionFromWindow(newLog, window);
    }

    // 신규: 배치 단위 세션 조회 및 증가량 계산
    @Transactional
    public Map<Long, Integer> countNewBoothSessions(
            List<AnalyticsLog> logs
    ) {

        Map<Long, Integer> result = new LinkedHashMap<>();

        if (logs == null || logs.isEmpty()) {
            return result;
        }

        // 1. 부스 ID별 배치 로그 분류
        Map<Long, List<AnalyticsLog>> logsByBooth = new LinkedHashMap<>();

        for (AnalyticsLog log : logs) {

            if (!isEligible(log)) {
                continue;
            }

            logsByBooth
                    .computeIfAbsent(
                            log.getBoothId(),
                            key -> new ArrayList<>()
                    )
                    .add(log);
        }

        // 2. 부스별 처리
        for (Map.Entry<Long, List<AnalyticsLog>> entry
                : logsByBooth.entrySet()) {

            Long boothId = entry.getKey();
            List<AnalyticsLog> boothLogs = entry.getValue();

            Set<String> actorKeys = boothLogs.stream()
                    .map(AnalyticsLog::getActorKey)
                    .collect(Collectors.toSet());

            // DB와 Java의 문자열 비교 차이에 대비
            if (actorKeys.stream().anyMatch(
                    key -> !BATCH_ACTOR_KEY.matcher(key).matches()
            )) {
                countIndividually(boothLogs, result);
                continue;
            }

            LocalDateTime since = boothLogs.stream()
                    .map(AnalyticsLog::getCreatedAt)
                    .min(LocalDateTime::compareTo)
                    .orElseThrow()
                    .minusMinutes(
                            AnalyticsSessionAggregator.VISITOR_SESSION_TIMEOUT_MINUTES
                    );

            // 3. 여러 방문자의 기록을 한 번에 조회
            List<AnalyticsLog> window =
                    analyticsLogRepository.findViewLogsByBoothActorsSince(
                            boothId,
                            actorKeys,
                            AnalyticsActionType.BOOTH_VIEW,
                            since
                    );

            // SQL 문자열 비교 결과가 Java의 키와 다르면
            // 기존 개별 조회 방식으로 처리
            if (window.stream().anyMatch(
                    log -> !actorKeys.contains(log.getActorKey())
            )) {
                countIndividually(boothLogs, result);
                continue;
            }

            // 4. 조회된 기록을 방문자별로 분류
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
            for (AnalyticsLog log : boothLogs) {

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

                // DB와 Java의 시간 정밀도 차이가 영향을
                // 줄 수 있는 경계값은 기존 조회 방식 사용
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
                    newSession = isNewBoothSession(log);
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
                    result.merge(boothId, 1, Integer::sum);
                }
            }
        }

        return result;
    }

    // 기존 방식으로 신규 세션 증가량 계산
    private void countIndividually(
            List<AnalyticsLog> logs,
            Map<Long, Integer> result
    ) {
        for (AnalyticsLog log : logs) {
            if (isNewBoothSession(log)) {
                result.merge(
                        log.getBoothId(),
                        1,
                        Integer::sum
                );
            }
        }
    }

    // 세션 판단 대상 여부 검증
    private boolean isEligible(AnalyticsLog log) {

        return log != null
                && log.getActionType() == AnalyticsActionType.BOOTH_VIEW
                && log.getBoothId() != null
                && log.getCreatedAt() != null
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
}