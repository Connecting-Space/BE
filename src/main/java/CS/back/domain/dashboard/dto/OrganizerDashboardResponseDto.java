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
