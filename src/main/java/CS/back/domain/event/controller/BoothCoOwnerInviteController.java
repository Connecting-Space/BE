package CS.back.domain.event.controller;

import CS.back.domain.booth.dto.BoothOwnerMemberDto;
import CS.back.domain.event.dto.BoothCoOwnerInviteClaimRequestDto;
import CS.back.domain.event.dto.BoothCoOwnerInvitePreviewDto;
import CS.back.domain.event.service.BoothCoOwnerInviteService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/booth-co-owner-invites")
@RequiredArgsConstructor
public class BoothCoOwnerInviteController {
    private final BoothCoOwnerInviteService boothCoOwnerInviteService;

    @GetMapping("/preview")
    public ResponseEntity<ApiResponse<BoothCoOwnerInvitePreviewDto>> preview(@RequestParam("token") String token) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, boothCoOwnerInviteService.preview(token));
    }

    @PostMapping("/claim")
    public ResponseEntity<ApiResponse<BoothOwnerMemberDto>> claim(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody BoothCoOwnerInviteClaimRequestDto body,
            HttpServletRequest request) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, boothCoOwnerInviteService.claim(memberId, body, request));
    }
}

