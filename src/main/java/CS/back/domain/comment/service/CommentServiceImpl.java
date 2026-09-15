package CS.back.domain.comment.service;

import static CS.back.domain.comment.entity.AuthorType.USER;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.board.entity.Board;
import CS.back.domain.board.entity.BoardScope;
import CS.back.domain.board.repository.BoardRepository;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.comment.dto.CommentRequestDto;
import CS.back.domain.comment.dto.CommentResponseDto;
import CS.back.domain.comment.dto.CommentUpdateDto;
import CS.back.domain.comment.entity.AuthorType;
import CS.back.domain.comment.entity.Comment;
import CS.back.domain.comment.repository.CommentRepository;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.domain.member.service.MemberService;
import CS.back.global.entity.TargetType;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import CS.back.global.util.ApiDateTimeFormat;
import java.time.LocalDateTime;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private static final String DELETED_CONTENT = "삭제된 댓글입니다.";

    private final MemberRepository memberRepository;
    private final MemberService memberService;
    private final CommentRepository commentRepository;

    private final BoothRepository boothRepository;
    private final EventRepository eventRepository;
    private final BoardRepository boardRepository;

    private final EventRoleRepository eventRoleRepository;
    private final AnalyticsLogService analyticsLogService;
    private final HttpServletRequest request;

    // ---------------------------
    // CREATE
    // ---------------------------
    @Override
    @Transactional
    public CommentResponseDto createComment(CommentRequestDto dto, Long memberId) {
        if (memberId == null) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Login required");
        }

        TargetType type = TargetType.valueOf(dto.getTargetType().toUpperCase());

        validateCommentTargetType(type);

        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        Comment parent = null;
        if (dto.getParentId() != null) {
            parent = commentRepository.findById(dto.getParentId())
                    .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "Parent comment not found"));

            if (!parent.getTargetType().equals(type) || !parent.getTargetId().equals(dto.getTargetId())) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "Parent comment target mismatch");
            }

            // depth 정책: 지금은 1뎁스만 허용
            if (parent.getDepth() >= 1) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "Cannot reply to a reply");
            }

            // 삭제된 댓글에 답글 금지(정책)
            if (parent.isDeleted()) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "Cannot reply to a deleted comment");
            }
        }

        Board boardForComment = null;
        if (type == TargetType.BOARD) {
            boardForComment = boardRepository
                    .findByIdWithBoothOwnerAndEvent(dto.getTargetId())
                    .orElseThrow(() -> new ApiException(ErrorCode.BOARD_NOT_FOUND));
            assertBoardAllowsComments(boardForComment);
        }

        // 익명 댓글 미지원 — 요청 바디 조작 시에도 항상 실명(member)으로 저장
        Comment comment = new Comment(false, type, dto.getTargetId(), dto.getContent(), member);

        if (type == TargetType.BOOTH) {
            Long eventContextId = dto.getEventId();
            if (eventContextId == null && parent != null) {
                eventContextId = parent.getEventId();
            }
            if (eventContextId != null) {
                ensureBoothLinkedToEvent(dto.getTargetId(), eventContextId);
                comment.setEventId(eventContextId);
            }
        }

        if (type == TargetType.BOARD && boardForComment != null && boardForComment.getEvent() != null) {
            comment.setEventId(boardForComment.getEvent().getId());
        }

        // rootId/depth 세팅 (핵심)
        if (parent == null) {
            comment.setDepth(0);
        } else {
            comment.setParent(parent);
            comment.setDepth(parent.getDepth() + 1);
            // 루트ID는 "부모의 rootId"를 따라감 (부모가 루트면 rootId = 부모 id)
            Long rootId = (parent.getRootId() != null) ? parent.getRootId() : parent.getId();
            comment.setRootId(rootId);
        }

        Comment saved = commentRepository.save(comment);

        // 루트 댓글이면 rootId = 자기 id로 확정 (1회 추가 save)
        if (parent == null) {
            saved.setRootId(saved.getId());
            saved = commentRepository.save(saved);
        }

        // 카운트 원자 업데이트(+1)
        increaseCommentsCountAtomic(type, dto.getTargetId());
        trackComment(type, dto.getTargetId(), memberId, saved.getEventId());

        // 단건 DTO 빌드해서 반환
        return buildSingleCommentDto(saved, memberId);
    }

    @Override
    @Transactional
    public CommentResponseDto updateComment(Long commentId, CommentUpdateDto dto, Long memberId) {
        if (memberId == null) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Login required");
        }
        if (dto == null || dto.getContent() == null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "content is required");
        }
        String trimmed = dto.getContent().trim();
        if (trimmed.isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "content must not be empty");
        }
        if (trimmed.length() > 2000) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "content too long");
        }

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "Comment not found"));
        if (comment.isDeleted()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "Cannot edit deleted comment");
        }
        Long authorId = (comment.getMember() != null) ? comment.getMember().getId() : null;
        if (authorId == null || !authorId.equals(memberId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "You can edit only your own comment");
        }

        comment.setContent(trimmed);
        comment.setEditedAt(LocalDateTime.now());
        Comment saved = commentRepository.save(comment);
        return buildSingleCommentDto(saved, memberId);
    }

    // ---------------------------
    // READ (루트 페이징 + depth1 replies 1회 로딩)
    // ---------------------------
    @Override
    @Transactional(readOnly = true)
    public List<CommentResponseDto> getComments(TargetType type, Long targetId, Long requesterMemberId) {

        validateCommentTargetType(type);

        if (type == TargetType.BOARD) {
            Optional<Board> ob = boardRepository.findById(targetId);
            if (ob.isPresent()) {
                Board b = ob.get();
                if (b.getScope() == BoardScope.EVENT_NOTICE && !b.isCommentsEnabled()) {
                    return Collections.emptyList();
                }
            }
        }

        // 기본: 루트 20개
        List<Long> rootIds = commentRepository.findRootIds(type, targetId, PageRequest.of(0, 20));
        if (rootIds.isEmpty()) return Collections.emptyList();

        List<Comment> roots = commentRepository.findByIdInFetchMember(rootIds);

        // IN 순서 보장 X → rootIds 순서대로 재정렬
        Map<Long, Comment> rootMap = new HashMap<>();
        for (Comment r : roots) rootMap.put(r.getId(), r);
        roots = rootIds.stream().map(rootMap::get).filter(Objects::nonNull).toList();

        List<Comment> replies = commentRepository.findDepth1RepliesByRootIdsFetch(rootIds);

        Map<Long, List<Comment>> repliesByRoot = new HashMap<>();
        for (Comment r : replies) {
            repliesByRoot.computeIfAbsent(r.getRootId(), k -> new ArrayList<>()).add(r);
        }

        TargetContext ctx = resolveTargetContext(type, targetId);

        Map<Long, AuthorType> eventAuthorTypeMap =
                (ctx.eventId != null) ? buildAuthorTypeMapForEvent(ctx.eventId, roots, repliesByRoot)
                        : Collections.emptyMap();

        List<CommentResponseDto> result = new ArrayList<>(roots.size());
        for (Comment root : roots) {
            ResolvedAuthor ra = resolveAuthor(ctx, root, eventAuthorTypeMap, requesterMemberId);

            List<CommentResponseDto> replyDtos = new ArrayList<>();
            for (Comment rep : repliesByRoot.getOrDefault(root.getId(), List.of())) {
                ResolvedAuthor rra = resolveAuthor(ctx, rep, eventAuthorTypeMap, requesterMemberId);
                Long parentId = (rep.getParent() != null) ? rep.getParent().getId() : null;

                replyDtos.add(new CommentResponseDto(
                        rep.getId(),
                        parentId,
                        rra.content,
                        rra.authorType,
                        rra.memberInfo,
                        null,
                        rra.isMine,
                        rra.isDeleted,
                        rep.getEditedAt() != null,
                        formatCreatedAt(rep.getCreatedAt()),
                        rep.getEventId()
                ));
            }

            result.add(new CommentResponseDto(
                    root.getId(),
                    null,
                    ra.content,
                    ra.authorType,
                    ra.memberInfo,
                    replyDtos,
                    ra.isMine,
                    ra.isDeleted,
                    root.getEditedAt() != null,
                    formatCreatedAt(root.getCreatedAt()),
                    root.getEventId()
            ));
        }
        return result;
    }

    // ---------------------------
    // DELETE (하이브리드)
    // ---------------------------
    @Override
    @Transactional
    public void deleteComment(Long commentId, Long requesterMemberId) {
        if (requesterMemberId == null) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Login required");
        }

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "Comment not found"));

        if (comment.isDeleted()) return; // 멱등

        Long authorId = (comment.getMember() != null) ? comment.getMember().getId() : null;
        boolean isAuthor = authorId != null && authorId.equals(requesterMemberId);
        if (!isAuthor && !memberService.isAdmin(requesterMemberId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "You can delete only your own comment");
        }

        TargetType targetType = comment.getTargetType();
        Long targetId = comment.getTargetId();

        int childCount = commentRepository.countByParentId(comment.getId());
        boolean hasReplies = childCount > 0;

        if (hasReplies) {
            comment.softDelete();
            commentRepository.save(comment);
            decreaseCommentsCountAtomic(targetType, targetId);
            return;
        }

        Long parentId = (comment.getParent() != null) ? comment.getParent().getId() : null;

        commentRepository.delete(comment);
        decreaseCommentsCountAtomic(targetType, targetId);

        if (parentId != null) {
            cleanupSoftDeletedParentIfOrphan(parentId);
        }
    }

    private void cleanupSoftDeletedParentIfOrphan(Long parentId) {
        Comment parent = commentRepository.findById(parentId).orElse(null);
        if (parent == null) return;
        if (!parent.isDeleted()) return;

        int remain = commentRepository.countByParentId(parentId);
        if (remain == 0) {
            commentRepository.delete(parent);
        }
    }

    // ---------------------------
    // DTO helpers
    // ---------------------------
    private CommentResponseDto buildSingleCommentDto(Comment comment, Long requesterMemberId) {
        TargetContext ctx = resolveTargetContext(comment.getTargetType(), comment.getTargetId());

        Map<Long, AuthorType> authorMap =
                (ctx.eventId != null)
                        ? buildAuthorTypeMapForEvent(ctx.eventId, List.of(comment), emptyRepliesByRoot(comment.getRootId()))
                        : Collections.emptyMap();

        ResolvedAuthor ra = resolveAuthor(ctx, comment, authorMap, requesterMemberId);

        Long parentId = (comment.getParent() != null) ? comment.getParent().getId() : null;

        return new CommentResponseDto(
                comment.getId(),
                parentId,
                ra.content,
                ra.authorType,
                ra.memberInfo,
                List.of(),
                ra.isMine,
                ra.isDeleted,
                comment.getEditedAt() != null,
                formatCreatedAt(comment.getCreatedAt()),
                comment.getEventId()
        );
    }

    private static String formatCreatedAt(LocalDateTime createdAt) {
        return ApiDateTimeFormat.format(createdAt);
    }

    private ResolvedAuthor resolveAuthor(TargetContext ctx,
                                         Comment c,
                                         Map<Long, AuthorType> eventAuthorTypeMap,
                                         Long requesterMemberId) {

        Long authorMemberId = (c.getMember() != null) ? c.getMember().getId() : null;
        boolean isMine = (authorMemberId != null && requesterMemberId != null && authorMemberId.equals(requesterMemberId));

        if (c.isDeleted()) {
            return new ResolvedAuthor(AuthorType.DELETED_USER, null, false, true, DELETED_CONTENT);
        }
        if (Boolean.TRUE.equals(c.getIsAnonymous())) {
            return new ResolvedAuthor(AuthorType.ANONYMOUS, null, isMine, false, c.getContent());
        }
        if (authorMemberId == null) {
            return new ResolvedAuthor(AuthorType.DELETED_USER, null, false, true, DELETED_CONTENT);
        }

        AuthorType authorType = USER;

        if (c.isAdminCreated()) {
            authorType = USER;
        } else if (ctx.boothOwnerId != null) {
            authorType = authorMemberId.equals(ctx.boothOwnerId) ? AuthorType.BOOTH_OWNER : USER;
        } else if (ctx.eventId != null) {
            authorType = eventAuthorTypeMap.getOrDefault(authorMemberId, USER);
        }

        CommentResponseDto.MemberInfoDto memberInfo =
                new CommentResponseDto.MemberInfoDto(
                        authorMemberId,
                        c.getAuthorName() != null ? c.getAuthorName() : c.getMember().getName(),
                        c.getAuthorProfileImageUrl() != null ? c.getAuthorProfileImageUrl() : c.getMember().getProfileImageUrl()
                );

        return new ResolvedAuthor(authorType, memberInfo, isMine, false, c.getContent());
    }

    private TargetContext resolveTargetContext(TargetType type, Long targetId) {
        if (type == TargetType.EVENT) {
            return new TargetContext(targetId, null);
        }

        if (type == TargetType.BOOTH) {
            Booth booth = boothRepository.findByIdWithOwner(targetId)
                    .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));
            Long ownerId = (booth.getOwner() != null) ? booth.getOwner().getId() : null;
            return new TargetContext(null, ownerId);
        }

        if (type == TargetType.BOARD) {
            Board board = boardRepository.findByIdWithBoothOwnerAndEvent(targetId)
                    .orElseThrow(() -> new ApiException(ErrorCode.BOARD_NOT_FOUND));

            if (board.getBooth() != null) {
                Long ownerId = (board.getBooth().getOwner() != null) ? board.getBooth().getOwner().getId() : null;
                return new TargetContext(null, ownerId);
            }
            if (board.getEvent() != null) {
                return new TargetContext(board.getEvent().getId(), null);
            }
        }

        return new TargetContext(null, null);
    }

    private Map<Long, AuthorType> buildAuthorTypeMapForEvent(Long eventId,
                                                             List<Comment> roots,
                                                             Map<Long, List<Comment>> repliesByRoot) {

        Set<Long> memberIds = new HashSet<>();
        for (Comment root : roots) {
            collectMemberIdForBadge(memberIds, root);
            // replies 맵 키는 스레드 루트 comment id. 루트의 rootId 가 null인 레거시 행도 root.getId()로 조회해야 함
            for (Comment rep : repliesByRoot.getOrDefault(root.getId(), List.of())) {
                collectMemberIdForBadge(memberIds, rep);
            }
        }
        if (memberIds.isEmpty()) return Collections.emptyMap();

        List<EventRole> roles = eventRoleRepository.findByEventIdAndMemberIds(eventId, memberIds);

        Map<Long, AuthorType> map = new HashMap<>();
        for (EventRole er : roles) {
            Long mid = er.getMember().getId();
            map.put(mid, switch (er.getRole()) {
                case ORGANIZER -> AuthorType.ORGANIZER;
                case STAFF -> AuthorType.STAFF;
                case JUDGE -> AuthorType.JUDGE;
                case BOOTH_OWNER -> AuthorType.BOOTH_OWNER;
            });
        }
        return map;
    }

    private void collectMemberIdForBadge(Set<Long> memberIds, Comment c) {
        if (c.isDeleted()) return;
        if (Boolean.TRUE.equals(c.getIsAnonymous())) return;
        if (c.getMember() == null) return;
        memberIds.add(c.getMember().getId());
    }

    private void increaseCommentsCountAtomic(TargetType type, Long targetId) {
        int updated;
        if (type == TargetType.BOOTH) {
            updated = boothRepository.updateCommentsCount(targetId, +1);
            if (updated == 0) throw new ApiException(ErrorCode.BOOTH_NOT_FOUND);
            return;
        }
        if (type == TargetType.EVENT) {
            updated = eventRepository.updateCommentsCount(targetId, +1);
            if (updated == 0) throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
            return;
        }
        if (type == TargetType.BOARD) {
            updated = boardRepository.updateCommentsCount(targetId, +1);
            if (updated == 0) throw new ApiException(ErrorCode.BOARD_NOT_FOUND);
        }
    }

    private void decreaseCommentsCountAtomic(TargetType type, Long targetId) {
        int updated;
        if (type == TargetType.BOOTH) {
            updated = boothRepository.updateCommentsCount(targetId, -1);
            if (updated == 0) throw new ApiException(ErrorCode.BOOTH_NOT_FOUND);
            return;
        }
        if (type == TargetType.EVENT) {
            updated = eventRepository.updateCommentsCount(targetId, -1);
            if (updated == 0) throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
            return;
        }
        if (type == TargetType.BOARD) {
            updated = boardRepository.updateCommentsCount(targetId, -1);
            if (updated == 0) throw new ApiException(ErrorCode.BOARD_NOT_FOUND);
        }
    }

    private record TargetContext(Long eventId, Long boothOwnerId) {}
    private record ResolvedAuthor(AuthorType authorType,
                                  CommentResponseDto.MemberInfoDto memberInfo,
                                  boolean isMine,
                                  boolean isDeleted,
                                  String content) {}

    private void validateCommentTargetType(TargetType type) {
        if(type == TargetType.COMMENT) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "Cannot comment on a comment");
        }

        if(!(type == TargetType.BOOTH || type == TargetType.EVENT || type == TargetType.BOARD)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "Unsupported targetType for comments");
        }
    }

    /** Map.of 는 null 키를 허용하지 않아 rootId 가 비어 있으면 NPE 가 난다 */
    private static Map<Long, List<Comment>> emptyRepliesByRoot(Long rootId) {
        if (rootId == null) {
            return Collections.emptyMap();
        }
        return Collections.singletonMap(rootId, List.of());
    }

    private void trackComment(TargetType type, Long targetId, Long memberId, Long eventContextId) {
        Long eventId = null;
        Long boothId = null;

        if (type == TargetType.EVENT) {
            eventId = targetId;
        } else if (type == TargetType.BOOTH) {
            boothId = targetId;
            eventId = eventContextId;
            if (eventId == null) {
                Booth booth = boothRepository.findById(targetId).orElse(null);
                if (booth != null) {
                    eventId = booth.getEvents().stream().findFirst().map(e -> e.getId()).orElse(null);
                }
            }
        } else if (type == TargetType.BOARD) {
            eventId = eventContextId;
        }

        analyticsLogService.track(
                eventId,
                boothId,
                memberId,
                analyticsLogService.resolveVisitorUuid(null, request),
                AnalyticsActionType.COMMENT,
                type.name(),
                request);
    }

    private void assertBoardAllowsComments(Board board) {
        if (board.getScope() == BoardScope.EVENT_NOTICE && !board.isCommentsEnabled()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이 공지에는 댓글을 달 수 없습니다.");
        }
    }

    private void ensureBoothLinkedToEvent(Long boothId, Long eventId) {
        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));
        boolean linked = booth.getEvents().stream().anyMatch(e -> e.getId().equals(eventId));
        if (!linked) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "Booth is not linked to the given event");
        }
    }
}
