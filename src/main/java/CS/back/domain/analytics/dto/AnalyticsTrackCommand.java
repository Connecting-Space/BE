package CS.back.domain.analytics.dto;

import CS.back.domain.analytics.entity.AnalyticsActionType;

/** analytics track POST 수신 후 비동기·배치 처리용 불변 커맨드 */
public record AnalyticsTrackCommand(
        Long eventId,
        Long boothId,
        Long memberId,
        String visitorUuid,
        String actorKey,
        AnalyticsActionType actionType,
        String targetKey) {}
