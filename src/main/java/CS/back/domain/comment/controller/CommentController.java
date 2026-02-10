package CS.back.domain.comment.controller;

import CS.back.domain.comment.dto.CommentRequestDto;
import CS.back.domain.comment.dto.CommentResponseDto;
import CS.back.domain.comment.entity.Comment;
import CS.back.domain.comment.mapper.CommentMapper;
import CS.back.domain.comment.service.CommentService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

//    private String extractVisitorId(HttpServletRequest req) {
//        Cookie[] cookies = req.getCookies();
//        if (cookies == null) return null;
//        for (Cookie c : cookies) {
//            if ("VISITOR_ID".equals(c.getName())) {
//                String[] parts = c.getValue().split(":");
//                if (parts.length == 2) return parts[0];
//            }
//        }
//        return null;
//    }

    @PostMapping
    public ResponseEntity<ApiResponse<CommentResponseDto>> create(@AuthenticationPrincipal Long memberId, @RequestBody CommentRequestDto dto, HttpServletRequest req) {
//        String visitorId = extractVisitorId(req);
        Comment created = commentService.createComment(dto, memberId);
        CommentResponseDto resDto = CommentMapper.toDto(created);
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, resDto);
    }

    @GetMapping("/{type}/{id}")
    public ResponseEntity<ApiResponse<List<CommentResponseDto>>> list(@PathVariable("type") String type, @PathVariable("id") Long id) {
        List<Comment> comments = commentService.getComments(type, id);
        List<CommentResponseDto> dtos = comments.stream()
                .map(CommentMapper::toDtoWithReplies)
                .collect(Collectors.toList());
        return ApiResponse.toResponseEntity(SuccessCode.OK, dtos);
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Long memberId, @PathVariable Long commentId, HttpServletRequest req) {
//        String visitorId = extractVisitorId(req);
        commentService.deleteComment(commentId, memberId);
        return SuccessCode.RESOURCE_DELETED.toResponseEntity();
    }
}
