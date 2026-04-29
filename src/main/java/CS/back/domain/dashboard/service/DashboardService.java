package CS.back.domain.dashboard.service;

import CS.back.domain.dashboard.dto.BoothOperatorDashboardResponseDto;
import CS.back.domain.dashboard.dto.OrganizerDashboardResponseDto;

public interface DashboardService {
    OrganizerDashboardResponseDto getOrganizerDashboard(Long eventId);
    BoothOperatorDashboardResponseDto getBoothOperatorDashboard(Long boothId);
}
