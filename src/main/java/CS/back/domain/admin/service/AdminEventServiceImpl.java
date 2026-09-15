package CS.back.domain.admin.service;

import CS.back.domain.admin.dto.AdminEventCountsUpdateRequest;
import CS.back.domain.admin.dto.ManualEventLikeRequest;
import CS.back.domain.admin.dto.ManualEventCommentRequest;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.domain.comment.entity.Comment;
import CS.back.domain.comment.repository.CommentRepository;
import CS.back.global.mapper.EventMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminEventServiceImpl implements AdminEventService {
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;
    private final CommentRepository commentRepository;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;

    @Override
    @Transactional
    public void updateEventCounts(Long eventId, AdminEventCountsUpdateRequest req) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found"));
        event.setLikesCount(req.getLikesCount());
        event.setCommentsCount(req.getCommentsCount());
        event.setViewsCount(req.getViewsCount());
        eventRepository.save(event);
    }

    @Override
    @Transactional
    public void createManualEventLike(Long eventId, ManualEventLikeRequest req, Long adminMemberId) {
        String createdAt = req.getCreatedAt();
        LocalDateTime createdDateTime = parseOrNow(createdAt);
        String sql = "INSERT INTO event_like (event_id, member_id, created_at) VALUES (?, ?, ?)";
        jdbcTemplate.update(sql, eventId, adminMemberId, createdDateTime);
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found"));
        event.setLikesCount(event.getLikesCount() + 1);
        eventRepository.save(event);
    }

    @Override
    @Transactional
    public void createManualEventComment(Long eventId, ManualEventCommentRequest req, Long adminMemberId) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found"));
        Member member = memberRepository.findById(adminMemberId).orElseThrow(() -> new IllegalArgumentException("Member not found"));
        LocalDateTime createdAt = parseOrNow(req.getCreatedAt());
        Comment comment = Comment.builder()
                .targetId(eventId)
                .targetType("EVENT")
                .member(member)
                .writerName(req.getWriterName())
                .writerProfileImageUrl(req.getWriterProfileImageUrl())
                .adminCreated(true)
                .content(req.getContent())
                .createdAt(createdAt)
                .build();
        commentRepository.save(comment);
        // Set root_id to self if root_id is null
        if (comment.getRootId() == null) {
            comment.setRootId(comment.getId());
            commentRepository.save(comment);
        }
        event.setCommentsCount(event.getCommentsCount() + 1);
        eventRepository.save(event);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventResponseDto> listEvents() {
        List<Event> events = eventRepository.findAllWithRoles();
        return EventMapper.toResponseDto(events);
    }

    private LocalDateTime parseOrNow(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.isEmpty()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(dateTimeStr, DateTimeFormatter.ISO_DATE_TIME);
        } catch (Exception ignored) {}
        try {
            return LocalDateTime.parse(dateTimeStr, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSSSSS"));
        } catch (Exception ignored) {}
        try {
            return LocalDateTime.parse(dateTimeStr, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS"));
        } catch (Exception ignored) {}
        try {
            return LocalDateTime.ofInstant(Instant.parse(dateTimeStr), ZoneId.systemDefault());
        } catch (Exception ignored) {}
        return LocalDateTime.now();
    }
}
