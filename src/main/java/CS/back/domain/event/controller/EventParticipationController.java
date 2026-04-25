package CS.back.domain.event.controller;

import CS.back.domain.event.dto.ApproveBoothSlotRequestDto;
import CS.back.domain.event.dto.ParticipationRequestResponseDto;
import CS.back.domain.event.service.EventParticipationService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/events/{eventId}/participation-requests")
@RequiredArgsConstructor
public class EventParticipationController {

    private final EventParticipationService eventParticipationService;

    @PostMapping
    public ResponseEntity<ApiResponse<ParticipationRequestResponseDto>> create(
            @AuthenticationPrincipal Long memberId, @PathVariable Long eventId) {
        ParticipationRequestResponseDto dto = eventParticipationService.createParticipationRequest(memberId, eventId);
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, dto);
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<ParticipationRequestResponseDto>> getMyPending(
            @AuthenticationPrincipal Long memberId, @PathVariable Long eventId) {
        return ApiResponse.toResponseEntity(
                SuccessCode.OK,
                eventParticipationService.getMyPendingRequest(memberId, eventId).orElse(null));
    }

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @GetMapping
    public ResponseEntity<ApiResponse<List<ParticipationRequestResponseDto>>> listPending(
            @AuthenticationPrincipal Long operatorMemberId, @PathVariable Long eventId) {
        List<ParticipationRequestResponseDto> list =
                eventParticipationService.listPendingRequests(operatorMemberId, eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, list);
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<Void>> withdraw(@AuthenticationPrincipal Long memberId, @PathVariable Long eventId) {
        eventParticipationService.withdrawOwnRequest(memberId, eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @DeleteMapping("/{targetMemberId}")
    public ResponseEntity<ApiResponse<Void>> dismiss(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @PathVariable Long targetMemberId) {
        eventParticipationService.dismissRequest(operatorMemberId, eventId, targetMemberId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @PostMapping("/approve-with-slot")
    public ResponseEntity<ApiResponse<Void>> approveWithSlot(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @Valid @RequestBody ApproveBoothSlotRequestDto body) {
        eventParticipationService.approveWithSlot(operatorMemberId, eventId, body);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }
}
