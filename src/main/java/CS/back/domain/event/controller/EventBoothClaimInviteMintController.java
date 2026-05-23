package CS.back.domain.event.controller;

import CS.back.domain.event.dto.BoothClaimInviteMintRequestDto;
import CS.back.domain.event.dto.BoothClaimInviteMintResponseDto;
import CS.back.domain.event.dto.BoothClaimInviteRevokeRequestDto;
import CS.back.domain.event.service.BoothClaimInviteService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events/{eventId}/booth-claim-invites")
@RequiredArgsConstructor
public class EventBoothClaimInviteMintController {
    private final BoothClaimInviteService boothClaimInviteService;

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @PostMapping
    public ResponseEntity<ApiResponse<BoothClaimInviteMintResponseDto>> mint(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @Valid @RequestBody BoothClaimInviteMintRequestDto body) {
        BoothClaimInviteMintResponseDto dto = boothClaimInviteService.mint(operatorMemberId, eventId, body);
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> revoke(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @Valid @RequestBody BoothClaimInviteRevokeRequestDto body) {
        boothClaimInviteService.revoke(operatorMemberId, eventId, body.getToken());
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }
}

