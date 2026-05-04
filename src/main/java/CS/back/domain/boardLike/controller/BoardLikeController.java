package CS.back.domain.boardLike.controller;

import CS.back.domain.boardLike.dto.BoardLikeResponseDto;
import CS.back.domain.boardLike.dto.BoardLikeStatusDto;
import CS.back.domain.boardLike.service.BoardLikeService;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/board-likes")
@RequiredArgsConstructor
public class BoardLikeController {

    private final BoardLikeService boardLikeService;

    @GetMapping("/{boardId}/status")
    public ResponseEntity<ApiResponse<BoardLikeStatusDto>> status(
            @AuthenticationPrincipal Long memberId, @PathVariable Long boardId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, boardLikeService.getStatus(memberId, boardId));
    }

    @PostMapping("/{boardId}/like")
    public ResponseEntity<ApiResponse<BoardLikeResponseDto>> likeBoard(
            @AuthenticationPrincipal Long memberId, @PathVariable Long boardId) {
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, boardLikeService.createBoardLike(memberId, boardId));
    }

    @DeleteMapping("/{boardId}/like")
    public ResponseEntity<ApiResponse<BoardLikeResponseDto>> unlikeBoard(
            @AuthenticationPrincipal Long memberId, @PathVariable Long boardId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, boardLikeService.deleteBoardLike(memberId, boardId));
    }
}
