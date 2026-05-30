package CS.back.domain.event.controller;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.event.dto.BoothClaimInviteClaimRequestDto;
import CS.back.domain.event.dto.BoothClaimInvitePreviewDto;
import CS.back.domain.event.service.BoothClaimInviteService;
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
@RequestMapping("/api/booth-claim-invites")
@RequiredArgsConstructor
public class BoothClaimInviteController {
    private final BoothClaimInviteService boothClaimInviteService;

    @GetMapping("/preview")
    public ResponseEntity<ApiResponse<BoothClaimInvitePreviewDto>> preview(@RequestParam("token") String token) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, boothClaimInviteService.preview(token));
    }

    @PostMapping("/claim")
    public ResponseEntity<ApiResponse<BoothResponseDto>> claim(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody BoothClaimInviteClaimRequestDto body,
            HttpServletRequest request) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, boothClaimInviteService.claim(memberId, body, request));
    }
}

