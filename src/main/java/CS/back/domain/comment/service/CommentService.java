package CS.back.domain.comment.service;

import CS.back.domain.comment.dto.CommentRequestDto;
import CS.back.domain.comment.dto.CommentResponseDto;
import CS.back.domain.comment.dto.CommentUpdateDto;
import CS.back.global.entity.TargetType;
import java.util.List;

public interface CommentService {
    CommentResponseDto createComment(CommentRequestDto dto, Long memberId);

    List<CommentResponseDto> getComments(TargetType type, Long targetId, Long requesterMemberId);

    void deleteComment(Long commentId, Long memberId);

    CommentResponseDto updateComment(Long commentId, CommentUpdateDto dto, Long memberId);
}
