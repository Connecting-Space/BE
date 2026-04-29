package CS.back.domain.analytics.dto;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AnalyticsTrackRequestDto {
    private Long boothId;
    private AnalyticsActionType actionType;
    private String visitorUuid;
    private String targetKey;
}
