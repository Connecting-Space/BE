package CS.back.domain.boardLike.controller;

import CS.back.domain.boardLike.dto.BoardLikeResponseDto;
import CS.back.domain.boardLike.dto.BoardLikeStatusDto;
import CS.back.domain.boardLike.dto.LikedBoardItemDto;
import CS.back.domain.boardLike.service.BoardLikeService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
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

    @GetMapping("/liked")
    public ResponseEntity<ApiResponse<Page<LikedBoardItemDto>>> getLikedBoards(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) int size) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, boardLikeService.getLikedBoards(memberId, page, size));
    }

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
