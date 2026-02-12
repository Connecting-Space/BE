package CS.back.domain.comment.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CommentRequestDto {
    private Boolean isAnonymous;
    private String targetType; // "event" or "booth"
    private Long targetId;
    private String content;
    private Long parentId; // optional, 대댓글일 경우 부모 comment id
}
