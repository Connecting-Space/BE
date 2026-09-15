package CS.back.domain.admin.service;

import CS.back.domain.admin.dto.AdminEventCountsUpdateRequest;
import CS.back.domain.admin.dto.ManualEventLikeRequest;
import CS.back.domain.admin.dto.ManualEventCommentRequest;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.mapper.EventMapper;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.domain.comment.repository.CommentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminEventServiceImpl implements AdminEventService {
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;
    private final CommentRepository commentRepository;
    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public void updateEventCounts(Long eventId, AdminEventCountsUpdateRequest req) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found: " + eventId));
        if (req.getViewCount() != null) event.setViewCount(req.getViewCount());
        if (req.getCooldownViewCount() != null) event.setCooldownViewCount(req.getCooldownViewCount());
        if (req.getCooldownViewCount() != null) event.setCooldownViewCountBackfilled(true);
        if (req.getLikesCount() != null) event.setLikesCount(req.getLikesCount());
        if (req.getCommentsCount() != null) event.setCommentsCount(req.getCommentsCount());
        if (req.getVisitorsCount() != null) event.setVisitorsCount(req.getVisitorsCount());
        eventRepository.save(event);
    }

    private LocalDateTime parseOrNow(String s) {
        if (s == null) return LocalDateTime.now();
        try {
            return LocalDateTime.parse(s);
        } catch (DateTimeParseException ignored) {}
        DateTimeFormatter f1 = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSSSSS");
        DateTimeFormatter f2 = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
        try { return LocalDateTime.parse(s, f1); } catch (DateTimeParseException ignored) {}
        try { return LocalDateTime.parse(s, f2); } catch (DateTimeParseException ignored) {}
        throw new IllegalArgumentException("Invalid createdAt format. Use ISO-8601 or 'yyyy-MM-dd HH:mm:ss.SSSSSS'");
    }

    @Override
    @Transactional
    public void createManualEventLike(Long eventId, ManualEventLikeRequest req, Long adminMemberId) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found: " + eventId));
        if (adminMemberId == null) throw new IllegalArgumentException("admin member id required");
        memberRepository.findById(adminMemberId).orElseThrow(() -> new IllegalArgumentException("Member not found: " + adminMemberId));

        LocalDateTime ts = parseOrNow(req.getCreatedAt());
        Timestamp tsSql = Timestamp.valueOf(ts);

        String sql = "INSERT INTO event_like (event_id, member_id, created_at, updated_at) VALUES (?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"});
            ps.setLong(1, eventId);
            ps.setLong(2, adminMemberId);
            ps.setTimestamp(3, tsSql);
            ps.setTimestamp(4, tsSql);
            return ps;
        }, keyHolder);

        Integer likes = event.getLikesCount();
        if (likes == null) likes = 0;
        event.setLikesCount(likes + 1);
        eventRepository.save(event);
    }

    @Override
    @Transactional
    public void createManualEventComment(Long eventId, ManualEventCommentRequest req, Long adminMemberId) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found: " + eventId));
        if (adminMemberId == null) throw new IllegalArgumentException("admin member id required");
        var adminMember = memberRepository.findById(adminMemberId).orElseThrow(() -> new IllegalArgumentException("Member not found: " + adminMemberId));

        LocalDateTime ts = parseOrNow(req.getCreatedAt());
        Timestamp tsSql = Timestamp.valueOf(ts);

        String sql = "INSERT INTO comment (is_anonymous, root_id, depth, target_type, target_id, content, event_id, edited_at, member_id, parent_id, created_at, updated_at, author_name, author_profile_image_url, admin_created) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"});
            ps.setBoolean(1, Boolean.TRUE.equals(req.getIsAnonymous()));
            ps.setObject(2, null);
            ps.setInt(3, req.getDepth() == null ? 0 : req.getDepth());
            ps.setString(4, "EVENT");
            ps.setLong(5, eventId);
            ps.setString(6, req.getContent());
            if (req.getEventId() != null) ps.setLong(7, req.getEventId()); else ps.setObject(7, null);
            ps.setObject(8, null);
            ps.setLong(9, adminMemberId);
            if (req.getParentId() != null) ps.setLong(10, req.getParentId()); else ps.setObject(10, null);
            ps.setTimestamp(11, tsSql);
            ps.setTimestamp(12, tsSql);
            ps.setString(13, req.getWriterName());
            ps.setString(14, req.getWriterProfileImageUrl());
            ps.setBoolean(15, true);
            return ps;
        }, keyHolder);

        Number genId = Objects.requireNonNull(keyHolder.getKey(), "Failed to insert comment");
        long commentId = genId.longValue();

        if (req.getDepth() == null || req.getDepth() == 0) {
            jdbcTemplate.update("UPDATE comment SET root_id = ? WHERE id = ?", commentId, commentId);
        }

        eventRepository.updateCommentsCount(eventId, 1);
    }

    @Override
    public List<EventResponseDto> listEvents() {
        List<Event> events = eventRepository.findAllWithRoles();
        return events.stream().map(EventMapper::toResponseDto).collect(Collectors.toList());
    }
}