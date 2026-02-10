package CS.back.domain.comment.service;

import static org.apache.logging.log4j.ThreadContext.isEmpty;

import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.comment.dto.CommentRequestDto;
import CS.back.domain.comment.entity.Comment;
import CS.back.domain.comment.repository.CommentRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.entity.TargetType;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public interface CommentService {
    Comment createComment(CommentRequestDto dto, Long memberId);

    List<Comment> getComments(String typeStr, Long targetId);

    void deleteComment(Long commentId, Long memberId);
}
