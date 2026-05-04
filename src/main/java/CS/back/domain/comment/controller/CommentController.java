package CS.back.domain.comment.controller;

import CS.back.domain.comment.dto.CommentRequestDto;
import CS.back.domain.comment.dto.CommentResponseDto;
import CS.back.domain.comment.dto.CommentUpdateDto;
import CS.back.domain.comment.service.CommentService;
import CS.back.global.entity.TargetType;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @PostMapping
    public ResponseEntity<ApiResponse<CommentResponseDto>> create(
            @AuthenticationPrincipal Long memberId,
            @RequestBody CommentRequestDto dto) {
        CommentResponseDto resDto = commentService.createComment(dto, memberId);
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, resDto);
    }

    @GetMapping("/{type}/{id}")
    public ResponseEntity<ApiResponse<List<CommentResponseDto>>> list(
            @AuthenticationPrincipal Long memberId,
            @PathVariable TargetType type,
            @PathVariable("id") Long id) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, commentService.getComments(type, id, memberId));
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long commentId) {
        commentService.deleteComment(commentId, memberId);
        return SuccessCode.RESOURCE_DELETED.toResponseEntity();
    }

    @PatchMapping("/{commentId}")
    public ResponseEntity<ApiResponse<CommentResponseDto>> update(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long commentId,
            @RequestBody CommentUpdateDto dto) {
        CommentResponseDto res = commentService.updateComment(commentId, dto, memberId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, res);
    }
}
