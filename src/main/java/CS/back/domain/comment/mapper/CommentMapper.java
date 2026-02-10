package CS.back.domain.comment.mapper;

import CS.back.domain.comment.dto.CommentResponseDto;
import CS.back.domain.comment.entity.Comment;
import java.util.List;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;

@UtilityClass
public class CommentMapper {
    public CommentResponseDto toDto(Comment c) {
        Long parentId = c.getParent() != null ? c.getParent().getId() : null;
        return new CommentResponseDto(c.getId(), parentId, c.getContent(), c.getVisitorId(), c.getMemberId(), c.getCreatedAt(), null);
    }

    public CommentResponseDto toDtoWithReplies(Comment c) {
        Long parentId = c.getParent() != null ? c.getParent().getId() : null;
        List<CommentResponseDto> replies = c.getReplies().stream()
                .map(CommentMapper::toDtoWithReplies)
                .collect(Collectors.toList());
        return new CommentResponseDto(c.getId(), parentId, c.getContent(), c.getVisitorId(), c.getMemberId(), c.getCreatedAt(), replies);
    }
}
