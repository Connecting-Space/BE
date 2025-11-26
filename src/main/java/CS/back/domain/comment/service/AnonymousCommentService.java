package CS.back.domain.comment.service;

import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.comment.dto.AnonymousCommentRequestDto;
import CS.back.domain.comment.entity.AnonymousComment;
import CS.back.domain.comment.repository.AnonymousCommentRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.global.entity.TargetType;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AnonymousCommentService {

    private final AnonymousCommentRepository anonymousCommentRepository;
    private final BoothRepository boothRepository;
    private final EventRepository eventRepository;

    @Transactional
    public AnonymousComment createComment(AnonymousCommentRequestDto dto, String visitorId) {
        TargetType type = TargetType.valueOf(dto.getTargetType().toUpperCase());

        if (visitorId == null || visitorId.isBlank())
            throw new ApiException(ErrorCode.UNAUTHORIZED, "visitorId required");

        if (type == TargetType.BOOTH) {
            Booth booth = boothRepository.findById(dto.getTargetId())
                    .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found"));
            booth.increaseCommentsCount();
            boothRepository.save(booth);
        }

        if (type == TargetType.EVENT) {
            Event event = eventRepository.findById(dto.getTargetId())
                    .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found"));
            event.increaseCommentsCount();
            eventRepository.save(event);
        }

        AnonymousComment comment = new AnonymousComment(type, dto.getTargetId(), dto.getContent(), visitorId);
        return anonymousCommentRepository.save(comment);
    }

    @Transactional(readOnly = true)
    public List<AnonymousComment> getComments(String targetType, Long targetId) {
        TargetType type = TargetType.valueOf(targetType.toUpperCase());
        return anonymousCommentRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc(type, targetId);
    }

    @Transactional
    public void deleteComment(Long commentId, String visitorId) {
        AnonymousComment comment = anonymousCommentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("Comment not found"));

        if (!comment.getVisitorId().equals(visitorId)) throw new IllegalArgumentException("Not allowed");

        if (comment.getTargetType() == TargetType.BOOTH) {
            Booth booth = boothRepository.findById(comment.getTargetId())
                    .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found"));
            booth.decreaseCommentsCount();
            boothRepository.save(booth);
        }

        if (comment.getTargetType() == TargetType.EVENT) {
            Event event = eventRepository.findById(comment.getTargetId())
                    .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found"));
            event.decreaseCommentsCount();
            eventRepository.save(event);
        }

        anonymousCommentRepository.delete(comment);
    }
}
