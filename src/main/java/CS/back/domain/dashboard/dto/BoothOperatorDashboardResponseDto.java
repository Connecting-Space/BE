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

    @Getter
    @Builder
    public static class LinkClickMetricDto {
        private String targetKey;
        private long value;
    }
}
