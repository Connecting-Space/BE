package CS.back.domain.admin.service;

import CS.back.domain.admin.dto.AdminBoothCountsUpdateRequest;
import CS.back.domain.admin.dto.ManualCommentRequest;
import CS.back.domain.admin.dto.ManualLikeRequest;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.dto.BoothPublicListItemDto;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.comment.repository.CommentRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import jakarta.persistence.EntityManager;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminBoothServiceImpl implements AdminBoothService {

    private final BoothRepository boothRepository;
    private final MemberRepository memberRepository;
    private final CommentRepository commentRepository;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager em;

    @Override
    @Transactional
    public void updateBoothCounts(Long boothId, AdminBoothCountsUpdateRequest req) {
        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new IllegalArgumentException("Booth not found: " + boothId));

        if (req.getViewCount() != null) booth.setViewCount(req.getViewCount());
        if (req.getCooldownViewCount() != null) booth.setCooldownViewCount(req.getCooldownViewCount());
        if (req.getCooldownViewCount() != null) booth.setCooldownViewCountBackfilled(true);
        if (req.getLikesCount() != null) booth.setLikesCount(req.getLikesCount());
        if (req.getCommentsCount() != null) booth.setCommentsCount(req.getCommentsCount());
        if (req.getVisitorsCount() != null) booth.setVisitorsCount(req.getVisitorsCount());

        boothRepository.save(booth);
    }

    private LocalDateTime parseOrNow(String s) {
        if (s == null) return LocalDateTime.now();
        // try ISO
        try {
            return LocalDateTime.parse(s);
        } catch (DateTimeParseException ignored) {}
        // try SQL-style with space and microseconds
        DateTimeFormatter f1 = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSSSSS");
        DateTimeFormatter f2 = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
        try {
            return LocalDateTime.parse(s, f1);
        } catch (DateTimeParseException ignored) {}
        try {
            return LocalDateTime.parse(s, f2);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid createdAt format. Use ISO-8601 or 'yyyy-MM-dd HH:mm:ss.SSSSSS'", e);
        }
    }

    @Override
    @Transactional
    public void createManualBoothLike(Long boothId, ManualLikeRequest req, Long adminMemberId) {
        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new IllegalArgumentException("Booth not found: " + boothId));

        if (adminMemberId == null) {
            throw new IllegalArgumentException("admin member id required");
        }
        memberRepository.findById(adminMemberId)
                .orElseThrow(() -> new IllegalArgumentException("Member not found: " + adminMemberId));

        LocalDateTime ts = parseOrNow(req.getCreatedAt());
        Timestamp tsSql = Timestamp.valueOf(ts);

        String sql = "INSERT INTO booth_like (booth_id, member_id, event_id, created_at, updated_at) VALUES (?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"});
            ps.setLong(1, boothId);
            ps.setLong(2, adminMemberId);
            if (req.getEventId() != null) ps.setLong(3, req.getEventId()); else ps.setObject(3, null);
            ps.setTimestamp(4, tsSql);
            ps.setTimestamp(5, tsSql);
            return ps;
        }, keyHolder);

        // increment likesCount on Booth
        Integer likes = booth.getLikesCount();
        if (likes == null) likes = 0;
        booth.setLikesCount(likes + 1);
        boothRepository.save(booth);
    }

    @Override
    @Transactional
    public void createManualBoothComment(Long boothId, ManualCommentRequest req, Long adminMemberId) {
        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new IllegalArgumentException("Booth not found: " + boothId));

        if (adminMemberId == null) {
            throw new IllegalArgumentException("admin member id required");
        }
        Member adminMember = memberRepository.findById(adminMemberId)
                .orElseThrow(() -> new IllegalArgumentException("Member not found: " + adminMemberId));

        LocalDateTime ts = parseOrNow(req.getCreatedAt());
        Timestamp tsSql = Timestamp.valueOf(ts);

        // Insert comment and retrieve generated id
        String sql = "INSERT INTO comment (is_anonymous, root_id, depth, target_type, target_id, content, event_id, edited_at, member_id, parent_id, created_at, updated_at, author_name, author_profile_image_url, admin_created) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"});
            ps.setBoolean(1, Boolean.TRUE.equals(req.getIsAnonymous()));
            // root_id: null for now, update after insert if needed
            ps.setObject(2, null);
            ps.setInt(3, req.getDepth() == null ? 0 : req.getDepth());
            ps.setString(4, "BOOTH");
            ps.setLong(5, boothId);
            ps.setString(6, req.getContent());
            if (req.getEventId() != null) ps.setLong(7, req.getEventId()); else ps.setObject(7, null);
            ps.setObject(8, null); // edited_at
            ps.setLong(9, adminMemberId);
            if (req.getParentId() != null) ps.setLong(10, req.getParentId()); else ps.setObject(10, null);
            ps.setTimestamp(11, tsSql);
            ps.setTimestamp(12, tsSql);
            ps.setString(13, req.getWriterName() != null ? req.getWriterName() : adminMember.getName());
            ps.setString(14, req.getWriterProfileImageUrl());
            ps.setBoolean(15, true);
            return ps;
        }, keyHolder);

        Number genId = Objects.requireNonNull(keyHolder.getKey(), "Failed to insert comment");
        long commentId = genId.longValue();

        // if root comment (depth==0), set root_id = comment id
        if (req.getDepth() == null || req.getDepth() == 0) {
            jdbcTemplate.update("UPDATE comment SET root_id = ? WHERE id = ?", commentId, commentId);
        }

        // increment commentsCount on Booth
        boothRepository.updateCommentsCount(boothId, 1);
    }

    @Override
    public List<BoothPublicListItemDto> listBooths() {
        List<Long> ids = boothRepository.findAllBoothIds();
        if (ids.isEmpty()) return List.of();
        List<BoothPublicListItemDto> dtos = boothRepository.findPublicListDtosByBoothIds(ids);
        // set searchText summary
        return dtos.stream().peek(d -> {
            String desc = d.getDescription();
            if (desc != null) {
                String s = desc.length() > 200 ? desc.substring(0, 200) : desc;
                d.setSearchText(s);
            }
        }).collect(Collectors.toList());
    }
}
