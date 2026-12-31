package CS.back.domain.analytics.dto;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsDeviceType;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

/** analytics track POST 수신 후 비동기·배치 처리용 불변 커맨드 */
public record AnalyticsTrackCommand(
        Long eventId,
        Long boothId,
        Long memberId,
        String visitorUuid,
        String actorKey,
        AnalyticsActionType actionType,
        String targetKey,
        String clientIp,
        AnalyticsDeviceType deviceType,
        LocalDateTime occurredAt) {

    public AnalyticsTrackCommand {
        Objects.requireNonNull(occurredAt, "occurredAt is required");
    }

    /** 서버 접수 시각을 UTC로 고정한다. 큐 대기·DB 재시도 시에는 다시 생성하지 않는다. */
    public AnalyticsTrackCommand(
            Long eventId, Long boothId, Long memberId, String visitorUuid,
            String actorKey, AnalyticsActionType actionType, String targetKey,
            String clientIp, AnalyticsDeviceType deviceType) {
        this(eventId, boothId, memberId, visitorUuid, actorKey, actionType,
                targetKey, clientIp, deviceType, LocalDateTime.now(ZoneOffset.UTC));
    }
}
