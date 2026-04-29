package CS.back.domain.dashboard.controller;

import CS.back.domain.dashboard.dto.BoothOperatorDashboardResponseDto;
import CS.back.domain.dashboard.dto.OrganizerDashboardResponseDto;
import CS.back.domain.dashboard.service.DashboardService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/events/{eventId}/organizer")
    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    public ResponseEntity<ApiResponse<OrganizerDashboardResponseDto>> getOrganizerDashboard(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId) {
        OrganizerDashboardResponseDto response = dashboardService.getOrganizerDashboard(eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    @GetMapping("/booths/{boothId}/operator")
    @PreAuthorize("@auth.isAdmin(#memberId) or @boothRoleAuth.isBoothOwner(#memberId, #boothId)")
    public ResponseEntity<ApiResponse<BoothOperatorDashboardResponseDto>> getBoothOperatorDashboard(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId) {
        BoothOperatorDashboardResponseDto response = dashboardService.getBoothOperatorDashboard(boothId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }
}
