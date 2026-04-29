package CS.back.domain.analytics.controller;

import CS.back.domain.analytics.dto.AnalyticsTrackRequestDto;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsLogService analyticsLogService;

    @PostMapping("/events/{eventId}/track")
    public ResponseEntity<ApiResponse<Void>> trackEventAction(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestBody AnalyticsTrackRequestDto requestDto,
            HttpServletRequest request) {
        String visitorUuid = analyticsLogService.resolveVisitorUuid(requestDto.getVisitorUuid(), request);
        analyticsLogService.track(
                eventId,
                requestDto.getBoothId(),
                memberId,
                visitorUuid,
                requestDto.getActionType(),
                requestDto.getTargetKey(),
                request);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }
}
