package CS.back.domain.dashboard.dto;

import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class BoothOperatorDashboardResponseDto {
    private Long boothId;
    private long uniqueViewUsers;
    private long cooldownTotalViewUsers;
    private long totalViews;
    private long totalInteractions;
    private long imageClickOrExpandCount;
    private long externalLinkClickCount;
    private List<LinkClickMetricDto> linkClickMetrics;
    private List<TrendPointDto> dailyViewTrend;
    private List<TrendPointDto> weeklyViewTrend;
    private List<TrendPointDto> dailyInteractionTrend;
    private List<TrendPointDto> weeklyInteractionTrend;

    @Getter
    @Builder
    public static class LinkClickMetricDto {
        private String targetKey;
        private long value;
    }

    @Getter
    @Builder
    public static class TrendPointDto {
        private String label;
        private long value;
    }
}
