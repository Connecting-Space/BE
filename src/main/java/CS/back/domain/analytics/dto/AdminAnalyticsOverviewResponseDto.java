package CS.back.domain.analytics.dto;

import CS.back.domain.dashboard.dto.DashboardTrendPointDto;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AdminAnalyticsOverviewResponseDto {

    private long totalLogs30d;
    private long viewEvents30d;
    private long uniqueActors30d;
    private long engagements30d;
    private long memberSignups7d;
    private long memberLogins7d;

    private long eventViews30d;
    private long boothViews30d;
    private long boardViews30d;
    private long boothLikes30d;
    private long eventLikes30d;
    private long comments30d;
    private long externalLinkClicks30d;
    private long boothOperations30d;

    private Double viewTrendChangePct7d;
    private Double engagementTrendChangePct7d;
    private Double viewTrendChangePct30d;
    private Double engagementTrendChangePct30d;

    private List<DashboardTrendPointDto> dailyViewTrend;
    private List<DashboardTrendPointDto> dailyViewTrend30;
    private List<DashboardTrendPointDto> weeklyViewTrend;
    private List<DashboardTrendPointDto> dailyEngagementTrend;
    private List<DashboardTrendPointDto> dailyEngagementTrend30;
    private List<DashboardTrendPointDto> weeklyEngagementTrend;
    private List<DashboardTrendPointDto> dailyMemberTrend;

    private List<ActionBreakdownDto> actionBreakdown;
    private List<EngagementMixDto> engagementMix;
    private List<TopEventDto> topEventsByViews;
    private List<TopBoothDto> topBoothsByViews;
    private List<TopBoothDto> topBoothsByEngagement;
    private List<DeviceMixDto> deviceTypeMix;
    private List<DashboardTrendPointDto> hourlyVisitorTrend;

    @Getter
    @Builder
    public static class DeviceMixDto {
        private String key;
        private String label;
        private long count;
    }

    @Getter
    @Builder
    public static class ActionBreakdownDto {
        private String actionType;
        private String label;
        private long count;
    }

    @Getter
    @Builder
    public static class EngagementMixDto {
        private String key;
        private String label;
        private long count;
    }

    @Getter
    @Builder
    public static class TopEventDto {
        private Long eventId;
        private String eventTitle;
        private long count;
    }

    @Getter
    @Builder
    public static class TopBoothDto {
        private Long boothId;
        private String boothTitle;
        private long count;
    }
}
