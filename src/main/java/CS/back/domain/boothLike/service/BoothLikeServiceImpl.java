package CS.back.domain.boothLike.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.mapper.BoothMapper;
import CS.back.domain.boothLike.dto.BoothLikeResponseDto;
import CS.back.domain.boothLike.dto.BoothLikeStatusDto;
import CS.back.domain.boothLike.dto.LikedBoothItemDto;
import CS.back.domain.boothLike.entity.BoothLike;
import CS.back.domain.boothLike.repository.BoothLikeRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BoothLikeServiceImpl implements BoothLikeService {

    private final BoothLikeRepository boothLikeRepository;
    private final BoothRepository boothRepository;
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;
    private final AnalyticsLogService analyticsLogService;
    private final HttpServletRequest request;

    @Override
    @Transactional
    public BoothLikeResponseDto createBoothLike(Long memberId, Long boothId, Long eventId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));

        Long resolvedEventId = resolveEventContext(boothId, eventId);

        Optional<BoothLike> existing = boothLikeRepository.findByMemberIdAndBoothId(memberId, boothId);
        if (existing.isPresent()) {
            BoothLike row = existing.get();
            if (row.getEventId() == null && resolvedEventId != null) {
                row.setEventId(resolvedEventId);
                boothLikeRepository.save(row);
            }
            long likeCount = effectiveLikeCount(booth);
            return new BoothLikeResponseDto(boothId, true, likeCount);
        }

        boothLikeRepository.saveAndFlush(new BoothLike(booth, member, resolvedEventId));
        booth.increaseLikesCount();
        boothRepository.save(booth);

        analyticsLogService.track(
                resolvedEventId,
                boothId,
                memberId,
                analyticsLogService.resolveVisitorUuid(null, request),
                AnalyticsActionType.BOOTH_LIKE,
                null,
                request);

        long likeCount = effectiveLikeCount(booth);
        return new BoothLikeResponseDto(boothId, true, likeCount);
    }

    @Override
    @Transactional
    public BoothLikeResponseDto deleteBoothLike(Long memberId, Long boothId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));

        if (boothLikeRepository.existsByMemberIdAndBoothId(memberId, boothId)) {
            boothLikeRepository.deleteByMemberIdAndBoothId(memberId, boothId);
            booth.decreaseLikesCount();
            boothRepository.save(booth);
        }

        long likeCount = effectiveLikeCount(boothRepository.findById(boothId).orElse(booth));
        return new BoothLikeResponseDto(boothId, false, likeCount);
    }

    @Override
    @Transactional(readOnly = true)
    public BoothLikeStatusDto getStatus(Long memberId, Long boothId) {
        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));

        long likeCount = effectiveLikeCount(booth);
        boolean liked =
                memberId != null && boothLikeRepository.existsByMemberIdAndBoothId(memberId, boothId);
        return new BoothLikeStatusDto(liked, likeCount);
    }

    /** 댓글 eventId 맥락과 동일: 요청 eventId → 연결 이벤트 검증 → 없으면 첫 연결 이벤트 */
    private Long resolveEventContext(Long boothId, Long eventId) {
        if (eventId != null) {
            if (!boothRepository.existsLinkedEvent(boothId, eventId)) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "Booth is not linked to the given event");
            }
            return eventId;
        }
        return boothRepository.findFirstLinkedEventIdByBoothId(boothId).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LikedBoothItemDto> getLikedBooths(Long memberId, int page, int size) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        Pageable pageable =
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<BoothLike> likes = boothLikeRepository.findAllByMemberIdOrderByCreatedAtDesc(memberId, pageable);

        Set<Long> eventIds = new HashSet<>();
        for (BoothLike like : likes.getContent()) {
            if (like.getEventId() != null) {
                eventIds.add(like.getEventId());
            }
        }
        Map<Long, String> eventTitles = loadEventTitles(eventIds);

        return likes.map(like -> {
            Booth booth = like.getBooth();
            Long eventId = like.getEventId();
            if (eventId == null) {
                eventId = boothRepository.findFirstLinkedEventIdByBoothId(booth.getId()).orElse(null);
            }
            String eventTitle = eventId != null ? eventTitles.get(eventId) : null;
            BoothResponseDto boothDto = BoothMapper.toResponseDto(booth);
            return LikedBoothItemDto.builder()
                    .booth(boothDto)
                    .eventId(eventId)
                    .eventTitle(eventTitle)
                    .build();
        });
    }

    private Map<Long, String> loadEventTitles(Set<Long> eventIds) {
        if (eventIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> out = new HashMap<>();
        for (Event event : eventRepository.findAllById(eventIds)) {
            if (event.getId() != null && event.getTitle() != null) {
                out.put(event.getId(), event.getTitle().trim());
            }
        }
        return out;
    }

    private static long effectiveLikeCount(Booth booth) {
        Integer n = booth.getLikesCount();
        return n != null ? n.longValue() : 0L;
    }
}
