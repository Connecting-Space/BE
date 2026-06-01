package CS.back.domain.analytics.controller;

import CS.back.domain.analytics.dto.AdminAnalyticsHourlyTrendResponseDto;
import CS.back.domain.analytics.dto.AdminAnalyticsLogPageResponseDto;
import CS.back.domain.analytics.dto.AdminAnalyticsOverviewResponseDto;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AdminAnalyticsAccessLogService;
import CS.back.domain.analytics.service.AdminAnalyticsService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/analytics")
public class AdminAnalyticsController {

    private final AdminAnalyticsService adminAnalyticsService;
    private final AdminAnalyticsAccessLogService adminAnalyticsAccessLogService;

    @GetMapping("/logs")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<ApiResponse<AdminAnalyticsLogPageResponseDto>> getRawLogs(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) Long boothId,
            @RequestParam(required = false) AnalyticsActionType actionType,
            @RequestParam(required = false) Long memberFilterId,
            @RequestParam(required = false) String memberName,
            @RequestParam(required = false) String memberEmail,
            @RequestParam(required = false) String visitorUuid,
            @RequestParam(required = false) String actorKey,
            @RequestParam(required = false) String clientIp,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        adminAnalyticsAccessLogService.logAccess(
                memberId,
                "eventId=%s, boothId=%s, actionType=%s, memberFilterId=%s, memberName=%s, memberEmail=%s, visitorUuid=%s, actorKey=%s, clientIp=%s, page=%d, size=%d"
                        .formatted(
                                eventId,
                                boothId,
                                actionType,
                                memberFilterId,
                                memberName,
                                memberEmail,
                                visitorUuid,
                                actorKey,
                                clientIp,
                                page,
                                size));
        AdminAnalyticsLogPageResponseDto response =
                adminAnalyticsService.getLogs(
                        eventId,
                        boothId,
                        actionType,
                        memberFilterId,
                        memberName,
                        memberEmail,
                        visitorUuid,
                        actorKey,
                        clientIp,
                        page,
                        size);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    @GetMapping("/overview")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<ApiResponse<AdminAnalyticsOverviewResponseDto>> getOverview(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) Long boothId,
            @RequestParam(required = false) AnalyticsActionType actionType,
            @RequestParam(required = false) Long memberFilterId,
            @RequestParam(required = false) String memberName,
            @RequestParam(required = false) String memberEmail,
            @RequestParam(required = false) String visitorUuid,
            @RequestParam(required = false) String actorKey,
            @RequestParam(required = false) String clientIp) {
        adminAnalyticsAccessLogService.logAccess(
                memberId,
                "overview eventId=%s, boothId=%s, actionType=%s, memberFilterId=%s, memberName=%s, memberEmail=%s, clientIp=%s"
                        .formatted(eventId, boothId, actionType, memberFilterId, memberName, memberEmail, clientIp));
        AdminAnalyticsOverviewResponseDto response =
                adminAnalyticsService.getOverview(
                        eventId,
                        boothId,
                        actionType,
                        memberFilterId,
                        memberName,
                        memberEmail,
                        visitorUuid,
                        actorKey,
                        clientIp);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    @GetMapping("/hourly-trend")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<ApiResponse<AdminAnalyticsHourlyTrendResponseDto>> getHourlyTrend(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) Long boothId,
            @RequestParam(required = false) AnalyticsActionType actionType,
            @RequestParam(required = false) Long memberFilterId,
            @RequestParam(required = false) String memberName,
            @RequestParam(required = false) String memberEmail,
            @RequestParam(required = false) String visitorUuid,
            @RequestParam(required = false) String actorKey,
            @RequestParam(required = false) String clientIp,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    java.time.LocalDate date) {
        adminAnalyticsAccessLogService.logAccess(
                memberId,
                "hourly-trend date=%s, eventId=%s, boothId=%s, actionType=%s"
                        .formatted(date, eventId, boothId, actionType));
        AdminAnalyticsHourlyTrendResponseDto response =
                adminAnalyticsService.getHourlyTrendForDate(
                        eventId,
                        boothId,
                        actionType,
                        memberFilterId,
                        memberName,
                        memberEmail,
                        visitorUuid,
                        actorKey,
                        clientIp,
                        date);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }
}
