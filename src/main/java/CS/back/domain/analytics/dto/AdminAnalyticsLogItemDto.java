package CS.back.domain.analytics.dto;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AdminAnalyticsLogItemDto {
    private Long id;
    private Long eventId;
    private Long boothId;
    private AnalyticsActionType actionType;
    private Long memberId;
    private String visitorUuid;
    private String actorKey;
    private String targetKey;
    private LocalDateTime createdAt;
}
