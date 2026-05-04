package CS.back.domain.event.controller;

import CS.back.domain.event.dto.BoothSlotAssignmentResponseDto;
import CS.back.domain.event.dto.LinkBoothToSlotRequestDto;
import CS.back.domain.event.dto.LinkBoothToSlotResponseDto;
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
@RequestMapping("/api/events/{eventId}/booth-slot-assignments")
@RequiredArgsConstructor
public class EventBoothSlotAssignmentController {

    private final EventParticipationService eventParticipationService;

    /**
     * 배치도 조회 화면에서 슬롯별 배정을 맵 JSON과 병합하기 위해 공개(로그인 불필요) 조회를 허용합니다.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<BoothSlotAssignmentResponseDto>>> listAssignments(
            @AuthenticationPrincipal Long operatorMemberId, @PathVariable Long eventId) {
        List<BoothSlotAssignmentResponseDto> list =
                eventParticipationService.listSlotAssignments(operatorMemberId, eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, list);
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<BoothSlotAssignmentResponseDto>> getMyAssignment(
            @AuthenticationPrincipal Long memberId, @PathVariable Long eventId) {
        return ApiResponse.toResponseEntity(
                SuccessCode.OK,
                eventParticipationService.getMySlotAssignment(memberId, eventId).orElse(null));
    }

    @PostMapping("/me/link")
    public ResponseEntity<ApiResponse<LinkBoothToSlotResponseDto>> linkBooth(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @Valid @RequestBody LinkBoothToSlotRequestDto body) {
        LinkBoothToSlotResponseDto dto = eventParticipationService.linkBoothToAssignedSlot(memberId, eventId, body);
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @PostMapping("/slots/{slotId}/link")
    public ResponseEntity<ApiResponse<LinkBoothToSlotResponseDto>> linkBoothForOrganizer(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @PathVariable String slotId,
            @Valid @RequestBody LinkBoothToSlotRequestDto body) {
        LinkBoothToSlotResponseDto dto =
                eventParticipationService.linkBoothToSlotForOrganizer(operatorMemberId, eventId, slotId, body);
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @DeleteMapping("/slots/{slotId}/link")
    public ResponseEntity<ApiResponse<Void>> clearSlotLink(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @PathVariable String slotId) {
        eventParticipationService.clearSlotLinkForOrganizer(operatorMemberId, eventId, slotId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }

    /**
     * 부스 연결이 끊긴 슬롯에서 회원 배정·미사용 초대 토큰을 제거하고 BOOTH_OWNER 역할을 해제합니다. 이후 새 초대 링크 발급이 가능합니다.
     */
    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @DeleteMapping("/slots/{slotId}/invite-reservation")
    public ResponseEntity<ApiResponse<Void>> resetSlotInviteReservation(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @PathVariable String slotId) {
        eventParticipationService.resetSlotInviteReservationForOrganizer(operatorMemberId, eventId, slotId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }
}
