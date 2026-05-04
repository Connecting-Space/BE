package CS.back.domain.boothLike.controller;

import CS.back.domain.boothLike.dto.BoothLikeResponseDto;
import CS.back.domain.boothLike.dto.BoothLikeStatusDto;
import CS.back.domain.boothLike.service.BoothLikeService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/booth-likes")
@RequiredArgsConstructor
public class BoothLikeController {

    private final BoothLikeService boothLikeService;

    @GetMapping("/{boothId}/status")
    public ResponseEntity<ApiResponse<BoothLikeStatusDto>> status(
            @AuthenticationPrincipal Long memberId, @PathVariable Long boothId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, boothLikeService.getStatus(memberId, boothId));
    }

    @PostMapping("/{boothId}/like")
    public ResponseEntity<ApiResponse<BoothLikeResponseDto>> likeBooth(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId,
            @RequestParam(value = "eventId", required = false) Long eventId) {
        return ApiResponse.toResponseEntity(
                SuccessCode.CREATED, boothLikeService.createBoothLike(memberId, boothId, eventId));
    }

    @DeleteMapping("/{boothId}/like")
    public ResponseEntity<ApiResponse<BoothLikeResponseDto>> unlikeBooth(
            @AuthenticationPrincipal Long memberId, @PathVariable Long boothId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, boothLikeService.deleteBoothLike(memberId, boothId));
    }
}
