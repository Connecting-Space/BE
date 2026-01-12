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

import java.util.*;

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

        // parent 처리: parentId가 주어지면 부모 댓글이 존재하고 같은 target인지 확인 후 연관
        if (dto.getParentId() != null) {
            AnonymousComment parent = anonymousCommentRepository.findById(dto.getParentId())
                    .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "Parent comment not found"));
            if (!parent.getTargetType().equals(comment.getTargetType()) || !parent.getTargetId().equals(comment.getTargetId())) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "Parent comment target mismatch");
            }
            // 금지: 대댓글의 대댓글 생성 금지 (only one parent level)
            if (parent.getParent() != null) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "Cannot reply to a reply");
            }
            // Set parent on child and persist child directly so ID is generated and returned
            comment.setParent(parent);
            return anonymousCommentRepository.save(comment);
        }

        return anonymousCommentRepository.save(comment);
    }

    @Transactional(readOnly = true)
    public List<AnonymousComment> getComments(String targetType, Long targetId) {
        TargetType type = TargetType.valueOf(targetType.toUpperCase());

        // Load all comments for the target in a single query to avoid N+1
        List<AnonymousComment> all = anonymousCommentRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc(type, targetId);

        if (all.isEmpty()) return Collections.emptyList();

        // Build map id -> comment and initialize replies container
        Map<Long, AnonymousComment> idMap = new HashMap<>();
        for (AnonymousComment c : all) {
            c.setReplies(new ArrayList<>());
            idMap.put(c.getId(), c);
        }

        // We'll assemble tree with only two levels: top-level roots and their direct replies.
        // Sort by createdAt ascending for stable child ordering
        all.sort(Comparator.comparing(AnonymousComment::getCreatedAt));

        List<AnonymousComment> roots = new ArrayList<>();
        for (AnonymousComment c : all) {
            AnonymousComment parent = c.getParent();
            if (parent == null) {
                roots.add(c);
            } else {
                // find the top-most ancestor for this parent (to flatten deeper nesting)
                Long pid = parent.getId();
                AnonymousComment parentEntity = idMap.get(pid);
                if (parentEntity == null) {
                    // parent not in map (inconsistent), treat as root
                    roots.add(c);
                    continue;
                }

                // If parentEntity is a reply (has its own parent), find ancestor which is top-level
                AnonymousComment topAncestor = parentEntity;
                while (true) {
                    AnonymousComment pOfTop = topAncestor.getParent();
                    if (pOfTop == null) break;
                    AnonymousComment next = idMap.get(pOfTop.getId());
                    if (next == null) break;
                    topAncestor = next;
                }

                // Attach current comment as a direct reply of the topAncestor (ensures only one reply-level)
                topAncestor.getReplies().add(c);
            }
        }

        // Match previous behavior: top-level comments ordered by createdAt DESC
        roots.sort(Comparator.comparing(AnonymousComment::getCreatedAt).reversed());

        return roots;
    }

    @Transactional
    public void deleteComment(Long commentId, String visitorId) {
        AnonymousComment comment = anonymousCommentRepository.findById(commentId)
                .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "Comment not found"));

        if (!comment.getVisitorId().equals(visitorId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Not allowed to delete this comment");
        }

        TargetType type = comment.getTargetType();
        if (type == TargetType.BOOTH) {
            Booth booth = boothRepository.findById(comment.getTargetId())
                    .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found"));
            booth.decreaseCommentsCount();
            boothRepository.save(booth);
        } else if (type == TargetType.EVENT) {
            Event event = eventRepository.findById(comment.getTargetId())
                    .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found"));
            event.decreaseCommentsCount();
            eventRepository.save(event);
        }

        anonymousCommentRepository.delete(comment);
    }
}
