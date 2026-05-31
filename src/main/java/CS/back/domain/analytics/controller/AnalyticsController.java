package CS.back.domain.analytics.controller;

import CS.back.domain.analytics.dto.AnalyticsTrackCommand;
import CS.back.domain.analytics.dto.AnalyticsTrackRequestDto;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsClientContext;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.analytics.service.AnalyticsTrackBufferService;
import CS.back.domain.booth.service.BoothService;
import CS.back.domain.event.entity.EventRoleType;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.ErrorCode;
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
    private final AnalyticsTrackBufferService analyticsTrackBufferService;
    private final EventRoleRepository eventRoleRepository;
    private final BoothService boothService;

    @PostMapping("/events/{eventId}/track")
    public ResponseEntity<ApiResponse<Void>> trackEventAction(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestBody AnalyticsTrackRequestDto requestDto,
            HttpServletRequest request) {
        if (memberId != null && requestDto.getActionType() != null) {
            if (requestDto.getActionType() == AnalyticsActionType.EVENT_VIEW
                    && eventRoleRepository.existsByEventIdAndMemberIdAndRole(
                            eventId, memberId, EventRoleType.ORGANIZER)) {
                return ApiResponse.toResponseEntity(SuccessCode.OK, null);
            }
            if ((requestDto.getActionType() == AnalyticsActionType.BOOTH_VIEW
                            || requestDto.getActionType() == AnalyticsActionType.EXTERNAL_LINK_CLICK)
                    && requestDto.getBoothId() != null
                    && boothService.isBoothOwner(memberId, requestDto.getBoothId())) {
                return ApiResponse.toResponseEntity(SuccessCode.OK, null);
            }
        }
        enqueueTrack(
                eventId,
                requestDto.getBoothId(),
                memberId,
                requestDto.getVisitorUuid(),
                requestDto.getActionType(),
                requestDto.getTargetKey(),
                requestDto.getDeviceType(),
                request);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }

    /**
     * Event id 없이 부스 단위로 트래킹할 때 사용합니다. 연결된 이벤트가 있으면 첫 이벤트 id를 로그에 넣고, 없으면 null입니다.
     */
    @PostMapping("/booths/{boothId}/track")
    public ResponseEntity<ApiResponse<Void>> trackBoothScopedAction(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId,
            @RequestBody AnalyticsTrackRequestDto requestDto,
            HttpServletRequest request) {
        if (requestDto.getActionType() == null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "actionType is required");
        }
        if (requestDto.getBoothId() != null && !requestDto.getBoothId().equals(boothId)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "boothId does not match path");
        }
        if (memberId != null) {
            if ((requestDto.getActionType() == AnalyticsActionType.BOOTH_VIEW
                            || requestDto.getActionType() == AnalyticsActionType.EXTERNAL_LINK_CLICK)
                    && boothService.isBoothOwner(memberId, boothId)) {
                return ApiResponse.toResponseEntity(SuccessCode.OK, null);
            }
        }
        Long eventId = boothService.findFirstLinkedEventId(boothId).orElse(null);
        enqueueTrack(
                eventId,
                boothId,
                memberId,
                requestDto.getVisitorUuid(),
                requestDto.getActionType(),
                requestDto.getTargetKey(),
                requestDto.getDeviceType(),
                request);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }

    private void enqueueTrack(
            Long eventId,
            Long boothId,
            Long memberId,
            String visitorUuid,
            AnalyticsActionType actionType,
            String targetKey,
            String deviceTypeHint,
            HttpServletRequest request) {
        if (actionType == null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "actionType is required");
        }
        String resolvedVisitorUuid = analyticsLogService.resolveVisitorUuid(visitorUuid, request);
        String actorKey =
                analyticsLogService.resolveActorKeyForTrack(memberId, resolvedVisitorUuid, request);
        AnalyticsClientContext clientContext =
                analyticsLogService.resolveClientContext(request, deviceTypeHint);
        analyticsTrackBufferService.enqueue(
                new AnalyticsTrackCommand(
                        eventId,
                        boothId,
                        memberId,
                        resolvedVisitorUuid,
                        actorKey,
                        actionType,
                        targetKey,
                        clientContext.clientIp(),
                        clientContext.deviceType()));
    }
}
