package CS.back.domain.dashboard.dto;

import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class OrganizerDashboardResponseDto {
    private long uniqueVisitors;
    private long cooldownTotalVisitors;
    private long totalParticipantUsers;
    private long totalContentViews;
    private long totalInteractions;
    private List<BoothMetricDto> topViewedBooths;
    private List<BoothMetricDto> topInteractedBooths;
    private List<CategoryMetricDto> topCategoriesByViews;
    private List<CategoryMetricDto> topCategoriesByInteractions;

    private List<DashboardTrendPointDto> dailyViewTrend;
    private List<DashboardTrendPointDto> dailyViewTrend30;
    private List<DashboardTrendPointDto> weeklyViewTrend;
    private List<DashboardTrendPointDto> dailyInteractionTrend;
    private List<DashboardTrendPointDto> dailyInteractionTrend30;
    private List<DashboardTrendPointDto> weeklyInteractionTrend;
    private Double viewTrendChangePct7d;
    private Double interactionTrendChangePct7d;
    private Double viewTrendChangePct30d;
    private Double interactionTrendChangePct30d;
    private Double viewTrendChangePct4w;
    private Double interactionTrendChangePct4w;

    private long sessionVisitors7d;
    private long sessionVisitors30d;
    private long sessionVisitors4w;
    private long uniqueVisitors7d;
    private long uniqueVisitors30d;
    private long uniqueVisitors4w;

    @Getter
    @Builder
    public static class BoothMetricDto {
        private Long boothId;
        private String boothName;
        private long value;
    }

    @Getter
    @Builder
    public static class CategoryMetricDto {
        private String category;
        private long value;
    }

}
