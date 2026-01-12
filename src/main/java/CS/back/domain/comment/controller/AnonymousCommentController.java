package CS.back.domain.comment.controller;

import CS.back.domain.comment.dto.AnonymousCommentRequestDto;
import CS.back.domain.comment.dto.AnonymousCommentResponseDto;
import CS.back.domain.comment.entity.AnonymousComment;
import CS.back.domain.comment.service.AnonymousCommentService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/anon-comments")
@RequiredArgsConstructor
public class AnonymousCommentController {

    private final AnonymousCommentService anonymousCommentService;

    private String extractVisitorId(HttpServletRequest req) {
        Cookie[] cookies = req.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if ("VISITOR_ID".equals(c.getName())) {
                String[] parts = c.getValue().split(":");
                if (parts.length == 2) return parts[0];
            }
        }
        return null;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AnonymousCommentResponseDto>> create(@RequestBody AnonymousCommentRequestDto dto, HttpServletRequest req) {
        String visitorId = extractVisitorId(req);
        AnonymousComment created = anonymousCommentService.createComment(dto, visitorId);
        AnonymousCommentResponseDto resDto = toDto(created);
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, resDto);
    }

    @GetMapping("/{type}/{id}")
    public ResponseEntity<ApiResponse<List<AnonymousCommentResponseDto>>> list(@PathVariable("type") String type, @PathVariable("id") Long id) {
        List<AnonymousComment> comments = anonymousCommentService.getComments(type, id);
        List<AnonymousCommentResponseDto> dtos = comments.stream()
                .map(this::toDtoWithReplies)
                .collect(Collectors.toList());
        return ApiResponse.toResponseEntity(SuccessCode.OK, dtos);
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> delete(@PathVariable Long commentId, HttpServletRequest req) {
        String visitorId = extractVisitorId(req);
        anonymousCommentService.deleteComment(commentId, visitorId);
        return SuccessCode.RESOURCE_DELETED.toResponseEntity();
    }

    private AnonymousCommentResponseDto toDto(AnonymousComment c) {
            Long parentId = c.getParent() != null ? c.getParent().getId() : null;
        return new AnonymousCommentResponseDto(c.getId(), parentId, c.getContent(), c.getVisitorId(), c.getCreatedAt(), null);
    }

    private AnonymousCommentResponseDto toDtoWithReplies(AnonymousComment c) {
        Long parentId = c.getParent() != null ? c.getParent().getId() : null;
        List<AnonymousCommentResponseDto> replies = c.getReplies().stream()
                .map(this::toDtoWithReplies)
                .collect(Collectors.toList());
        return new AnonymousCommentResponseDto(c.getId(), parentId, c.getContent(), c.getVisitorId(), c.getCreatedAt(), replies);
    }
}
