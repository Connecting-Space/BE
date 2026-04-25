package CS.back.domain.event.controller;

import CS.back.domain.event.dto.BoothSlotInviteClaimRequestDto;
import CS.back.domain.event.dto.BoothSlotInviteMintRequestDto;
import CS.back.domain.event.dto.BoothSlotInviteMintResponseDto;
import CS.back.domain.event.dto.BoothSlotInvitePreviewDto;
import CS.back.domain.event.dto.LinkBoothToSlotResponseDto;
import CS.back.domain.event.service.BoothSlotInviteService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/booth-slot-invites")
@RequiredArgsConstructor
public class BoothSlotInviteController {

    private final BoothSlotInviteService boothSlotInviteService;

    @GetMapping("/preview")
    public ResponseEntity<ApiResponse<BoothSlotInvitePreviewDto>> preview(@RequestParam("token") String token) {
        BoothSlotInvitePreviewDto dto = boothSlotInviteService.preview(token);
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    @PostMapping("/claim")
    public ResponseEntity<ApiResponse<LinkBoothToSlotResponseDto>> claim(
            @AuthenticationPrincipal Long memberId, @Valid @RequestBody BoothSlotInviteClaimRequestDto body) {
        LinkBoothToSlotResponseDto dto = boothSlotInviteService.claim(memberId, body);
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }
}
