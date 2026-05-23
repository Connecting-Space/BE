package CS.back.domain.event.controller;

import CS.back.domain.event.dto.BoothCoOwnerInviteMintRequestDto;
import CS.back.domain.event.dto.BoothCoOwnerInviteMintResponseDto;
import CS.back.domain.event.dto.BoothCoOwnerInviteRevokeRequestDto;
import CS.back.domain.event.service.BoothCoOwnerInviteService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/booths/{boothId}/co-owner-invites")
@RequiredArgsConstructor
public class BoothCoOwnerInviteMintController {
    private final BoothCoOwnerInviteService boothCoOwnerInviteService;

    @PostMapping
    public ResponseEntity<ApiResponse<BoothCoOwnerInviteMintResponseDto>> mint(
            @AuthenticationPrincipal Long requesterMemberId,
            @PathVariable Long boothId,
            @Valid @RequestBody BoothCoOwnerInviteMintRequestDto body) {
        BoothCoOwnerInviteMintResponseDto dto = boothCoOwnerInviteService.mint(requesterMemberId, boothId, body);
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> revoke(
            @AuthenticationPrincipal Long requesterMemberId,
            @PathVariable Long boothId,
            @Valid @RequestBody BoothCoOwnerInviteRevokeRequestDto body) {
        boothCoOwnerInviteService.revoke(requesterMemberId, boothId, body.getToken());
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }
}

