package CS.back.domain.comment.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.Instant;
import java.util.List;

@Getter
@AllArgsConstructor
public class CommentResponseDto {
    private Long id;
    private Long parentId; // 부모 댓글 id (있으면), 없으면 null
    private String content;
    private String visitorId;
    private Long memberId;
    private Instant createdAt;
    private List<CommentResponseDto> replies; // nested replies
}
