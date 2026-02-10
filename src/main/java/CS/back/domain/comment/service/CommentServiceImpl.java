package CS.back.domain.comment.service;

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
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private final MemberRepository memberRepository;
    private final CommentRepository commentRepository;
    private final BoothRepository boothRepository;
    private final EventRepository eventRepository;

    @Transactional
    public Comment createComment(CommentRequestDto dto, Long memberId) {
        TargetType type = TargetType.valueOf(dto.getTargetType().toUpperCase());

        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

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

        Comment comment = new Comment(type, dto.getTargetId(), dto.getContent(), memberId);

        // parent 처리: parentId가 주어지면 부모 댓글이 존재하고 같은 target인지 확인 후 연관
        if (dto.getParentId() != null) {
            Comment parent = commentRepository.findById(dto.getParentId())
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
            return commentRepository.save(comment);
        }

        return commentRepository.save(comment);
    }

    @Transactional(readOnly = true)
    public List<Comment> getComments(String targetType, Long targetId) {
        TargetType type = TargetType.valueOf(targetType.toUpperCase());

        // Load all comments for the target in a single query to avoid N+1
        List<Comment> all = commentRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc(type, targetId);

        if (all.isEmpty()) return Collections.emptyList();

        // Build map id -> comment and initialize replies container
        Map<Long, Comment> idMap = new HashMap<>();
        for (Comment c : all) {
            c.setReplies(new ArrayList<>());
            idMap.put(c.getId(), c);
        }

        // We'll assemble tree with only two levels: top-level roots and their direct replies.
        // Sort by createdAt ascending for stable child ordering
        all.sort(Comparator.comparing(Comment::getCreatedAt));

        List<Comment> roots = new ArrayList<>();
        for (Comment c : all) {
            Comment parent = c.getParent();
            if (parent == null) {
                roots.add(c);
            } else {
                // find the top-most ancestor for this parent (to flatten deeper nesting)
                Long pid = parent.getId();
                Comment parentEntity = idMap.get(pid);
                if (parentEntity == null) {
                    // parent not in map (inconsistent), treat as root
                    roots.add(c);
                    continue;
                }

                // If parentEntity is a reply (has its own parent), find ancestor which is top-level
                Comment topAncestor = parentEntity;
                while (true) {
                    Comment pOfTop = topAncestor.getParent();
                    if (pOfTop == null) break;
                    Comment next = idMap.get(pOfTop.getId());
                    if (next == null) break;
                    topAncestor = next;
                }

                // Attach current comment as a direct reply of the topAncestor (ensures only one reply-level)
                topAncestor.getReplies().add(c);
            }
        }

        // Match previous behavior: top-level comments ordered by createdAt DESC
        roots.sort(Comparator.comparing(Comment::getCreatedAt).reversed());

        return roots;
    }

    @Transactional
    public void deleteComment(Long commentId, Long memberId) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "Comment not found"));

        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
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

        commentRepository.delete(comment);
    }
}
