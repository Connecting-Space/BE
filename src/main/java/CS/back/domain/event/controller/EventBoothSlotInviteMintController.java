package CS.back.domain.event.controller;

import CS.back.domain.event.dto.BoothSlotInviteMintRequestDto;
import CS.back.domain.event.dto.BoothSlotInviteMintResponseDto;
import CS.back.domain.event.dto.BoothSlotInviteRevokeRequestDto;
import CS.back.domain.event.service.BoothSlotInviteService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events/{eventId}/booth-slot-invites")
@RequiredArgsConstructor
public class EventBoothSlotInviteMintController {

    private final BoothSlotInviteService boothSlotInviteService;

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @PostMapping
    public ResponseEntity<ApiResponse<BoothSlotInviteMintResponseDto>> mint(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @Valid @RequestBody BoothSlotInviteMintRequestDto body) {
        BoothSlotInviteMintResponseDto dto = boothSlotInviteService.mint(operatorMemberId, eventId, body);
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> revoke(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @Valid @RequestBody BoothSlotInviteRevokeRequestDto body) {
        boothSlotInviteService.revoke(operatorMemberId, eventId, body.getToken());
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }
}
