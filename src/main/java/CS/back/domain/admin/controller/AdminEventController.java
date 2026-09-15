package CS.back.domain.admin.controller;

import CS.back.domain.admin.dto.AdminEventCountsUpdateRequest;
import CS.back.domain.admin.dto.ManualEventLikeRequest;
import CS.back.domain.admin.dto.ManualEventCommentRequest;
import CS.back.domain.admin.service.AdminEventService;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/admin/events")
@RequiredArgsConstructor
public class AdminEventController {
    private final AdminEventService adminEventService;

    @GetMapping
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<ApiResponse<List<EventResponseDto>>> listEvents(@AuthenticationPrincipal Long memberId) {
        List<EventResponseDto> list = adminEventService.listEvents();
        return ApiResponse.toResponseEntity(SuccessCode.OK, list);
    }

    @PatchMapping("/{eventId}/counts")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<Void> updateEventCounts(@AuthenticationPrincipal Long memberId,
                                               @PathVariable Long eventId,
                                               @RequestBody @Valid AdminEventCountsUpdateRequest req) {
        adminEventService.updateEventCounts(eventId, req);
        return SuccessCode.OK.toResponseEntity();
    }

    @PostMapping("/{eventId}/likes/manual")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<Void> createManualEventLike(@AuthenticationPrincipal Long memberId,
                                                   @PathVariable Long eventId,
                                                   @RequestBody @Valid ManualEventLikeRequest req) {
        adminEventService.createManualEventLike(eventId, req, memberId);
        return SuccessCode.CREATED.toResponseEntity();
    }

    @PostMapping("/{eventId}/comments/manual")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<Void> createManualEventComment(@AuthenticationPrincipal Long memberId,
                                                      @PathVariable Long eventId,
                                                      @RequestBody @Valid ManualEventCommentRequest req) {
        adminEventService.createManualEventComment(eventId, req, memberId);
        return SuccessCode.CREATED.toResponseEntity();
    }
}
