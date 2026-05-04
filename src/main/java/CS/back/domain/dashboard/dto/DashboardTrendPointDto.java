package CS.back.domain.dashboard.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class DashboardTrendPointDto {
    private String label;
    private long value;
}
