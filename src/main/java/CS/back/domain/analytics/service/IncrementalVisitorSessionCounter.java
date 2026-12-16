package CS.back.domain.analytics.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class IncrementalVisitorSessionCounter {

    public enum Scope {
        BOOTH,
        EVENT
    }

    private final Scope scope;
    private final Long scopeId;
    private final String actorKey;

    // 15초 중복 제거에 필요한 상태
    private final Map<String, LocalDateTime> lastBurstAccepted =
            new HashMap<>();

    // 30분 세션 판단에 필요한 상태
    private LocalDateTime lastAccepted;

    // 로그 처리 순서 검증에 필요한 상태
    private LocalDateTime lastProcessedAt;
    private Long lastProcessedId;

    public IncrementalVisitorSessionCounter(
            Scope scope,
            Long scopeId,
            String actorKey) {

        this.scope = Objects.requireNonNull(scope);
        this.scopeId = Objects.requireNonNull(scopeId);
        this.actorKey = Objects.requireNonNull(actorKey);

        if (actorKey.isBlank()) {
            throw new IllegalArgumentException("actorKey is blank");
        }
    }

    /**
     * 신규 세션이면 1, 기존 세션 또는 중복 요청이면 0을 반환한다.
     *
     * 로그는 createdAt, id 기준 오름차순으로 전달해야 한다.
     */
    public int accept(AnalyticsLog log) {

        Objects.requireNonNull(log);

        if (!actorKey.equals(log.getActorKey())
                || !isInScope(log)) {

            throw new IllegalArgumentException(
                    "Log does not belong to this session scope"
            );
        }

        LocalDateTime currentTime =
                Objects.requireNonNull(log.getCreatedAt());

        Long currentId =
                Objects.requireNonNull(log.getId());

        // 1. 로그 처리 순서 검증
        if (lastProcessedAt != null) {

            if (currentTime.isBefore(lastProcessedAt)
                    || (currentTime.equals(lastProcessedAt)
                    && currentId <= lastProcessedId)) {

                throw new IllegalArgumentException(
                        "Logs must be processed in ascending order"
                );
            }
        }

        lastProcessedAt = currentTime;
        lastProcessedId = currentId;

        // 2. 15초 중복 제거
        String burstKey = resolveBurstKey(log);

        if (burstKey != null) {

            LocalDateTime previousBurst =
                    lastBurstAccepted.get(burstKey);

            if (previousBurst != null
                    && Duration.between(previousBurst, currentTime)
                    .getSeconds()
                    < AnalyticsSessionAggregator.VIEW_REQUEST_BURST_SECONDS) {

                return 0;
            }

            lastBurstAccepted.put(burstKey, currentTime);
        }

        // 3. 30분 신규 세션 판단
        boolean newSession =
                lastAccepted == null
                        || Duration.between(lastAccepted, currentTime)
                        .toMinutes()
                        >= AnalyticsSessionAggregator.VISITOR_SESSION_TIMEOUT_MINUTES;

        // 4. 마지막 유효 조회 시각 갱신
        lastAccepted = currentTime;

        return newSession ? 1 : 0;
    }

    // ========================================
    // 집계 상태 저장 및 복원
    // ========================================

    /**
     * 현재 집계 상태를 담는 불변 객체.
     */
    public record Snapshot(
            Scope scope,
            Long scopeId,
            String actorKey,
            Map<String, LocalDateTime> lastBurstAccepted,
            LocalDateTime lastAccepted,
            LocalDateTime lastProcessedAt,
            Long lastProcessedId
    ) {

        public Snapshot {
            lastBurstAccepted = Map.copyOf(lastBurstAccepted);
        }
    }

    /**
     * 현재 Counter의 집계 상태를 추출한다.
     */
    public Snapshot snapshot() {

        return new Snapshot(
                scope,
                scopeId,
                actorKey,
                lastBurstAccepted,
                lastAccepted,
                lastProcessedAt,
                lastProcessedId
        );
    }

    /**
     * 저장된 상태를 기반으로 새로운 Counter를 생성한다.
     */
    public static IncrementalVisitorSessionCounter restore(
            Snapshot snapshot) {

        Objects.requireNonNull(snapshot);

        IncrementalVisitorSessionCounter counter =
                new IncrementalVisitorSessionCounter(
                        snapshot.scope(),
                        snapshot.scopeId(),
                        snapshot.actorKey()
                );

        counter.lastBurstAccepted.putAll(
                snapshot.lastBurstAccepted()
        );

        counter.lastAccepted = snapshot.lastAccepted();
        counter.lastProcessedAt = snapshot.lastProcessedAt();
        counter.lastProcessedId = snapshot.lastProcessedId();

        return counter;
    }

    // ========================================
    // 집계 범위 및 중복 제거 대상 판단
    // ========================================

    private boolean isInScope(AnalyticsLog log) {

        AnalyticsActionType actionType = log.getActionType();

        if (scope == Scope.BOOTH) {

            return Objects.equals(scopeId, log.getBoothId())
                    && actionType == AnalyticsActionType.BOOTH_VIEW;
        }

        return Objects.equals(scopeId, log.getEventId())
                && (actionType == AnalyticsActionType.EVENT_VIEW
                || actionType == AnalyticsActionType.BOOTH_VIEW
                || actionType == AnalyticsActionType.BOARD_VIEW);
    }

    private String resolveBurstKey(AnalyticsLog log) {

        AnalyticsActionType actionType = log.getActionType();

        if (actionType == AnalyticsActionType.BOOTH_VIEW) {

            return log.getBoothId() == null
                    ? null
                    : "BOOTH_VIEW|booth:" + log.getBoothId();
        }

        if (actionType == AnalyticsActionType.EVENT_VIEW) {

            return log.getEventId() == null
                    ? null
                    : "EVENT_VIEW|event:" + log.getEventId();
        }

        if (actionType == AnalyticsActionType.BOARD_VIEW) {

            String targetKey = log.getTargetKey();

            if (targetKey != null && !targetKey.isBlank()) {

                return "BOARD_VIEW|board:" + targetKey.trim();
            }
        }

        return null;
    }
}