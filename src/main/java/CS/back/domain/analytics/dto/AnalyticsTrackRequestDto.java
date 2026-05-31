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
    /** MOBILE, DESKTOP, TABLET — 클라이언트 힌트(없으면 User-Agent로 추론) */
    private String deviceType;
}
