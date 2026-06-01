package CS.back.domain.analytics.dto;

import CS.back.domain.dashboard.dto.DashboardTrendPointDto;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AdminAnalyticsHourlyTrendResponseDto {

    /** yyyy-MM-dd (KST 기준 선택일) */
    private String date;

    private List<DashboardTrendPointDto> hourlyTrend;
}
