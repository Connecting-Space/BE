package CS.back.domain.analytics.dto;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AdminAnalyticsLogItemDto {
    private Long id;
    private Long eventId;
    /** eventId가 있을 때만 채워짐 */
    private String eventTitle;
    private Long boothId;
    /** boothId가 있을 때만 채워짐 */
    private String boothTitle;
    private AnalyticsActionType actionType;
    private Long memberId;
    /** memberId가 있을 때만 채워짐 */
    private String memberName;
    private String visitorUuid;
    private String actorKey;
    private String targetKey;
    /** ISO-8601 with offset (e.g. `2026-05-30T07:57:27Z`) — DB wall clock is UTC */
    private String createdAt;
}
