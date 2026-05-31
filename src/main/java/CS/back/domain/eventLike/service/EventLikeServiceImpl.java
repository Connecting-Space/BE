package CS.back.domain.eventLike.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleType;
import CS.back.domain.event.mapper.EventMapper;
import CS.back.domain.event.service.EventCooldownViewSyncService;
import CS.back.domain.event.service.EventService;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.eventLike.dto.EventLikeResponseDto;
import CS.back.domain.eventLike.dto.EventLikeStatusDto;
import CS.back.domain.eventLike.entity.EventLike;
import CS.back.domain.eventLike.repository.EventLikeRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class EventLikeServiceImpl implements EventLikeService {
    private final EventLikeRepository eventLikeRepository;
    private final EventRepository eventRepository;
    private final EventRoleRepository eventRoleRepository;
    private final MemberRepository memberRepository;
    private final AnalyticsLogService analyticsLogService;
    private final EventCooldownViewSyncService eventCooldownViewSyncService;
    private final EventService eventService;
    private final HttpServletRequest request;

    /**
     * {@code event_like} 행 수와 {@link Event#likesCount} 컬럼을 맞춥니다.
     * 목록/상세({@code EventMapper})는 엔티티의 likesCount를 쓰므로, 좋아요 API만 갱신하면 수치가 어긋났습니다.
     */
    private long syncEventLikesCountColumn(Long eventId) {
        long likeCount = eventLikeRepository.countByEventId(eventId);
        Event event = eventRepository.findById(eventId).orElse(null);
        if (event != null) {
            int capped = likeCount > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) likeCount;
            event.setLikesCount(capped);
            eventRepository.save(event);
        }
        return likeCount;
    }

    @Override
    @Transactional(readOnly = true)
    public EventLikeStatusDto getStatus(Long memberId, Long eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }
        long likeCount = eventLikeRepository.countByEventId(eventId);
        boolean liked =
                memberId != null && eventLikeRepository.existsByMemberIdAndEventId(memberId, eventId);
        return new EventLikeStatusDto(liked, likeCount);
    }

    @Override
    @Transactional
    public EventLikeResponseDto createEventLike(Long memberId, Long eventId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        EventLike eventLike = new EventLike(event, member);

        try {
            eventLikeRepository.saveAndFlush(eventLike);
        } catch (DataIntegrityViolationException e) {
            if(!eventLikeRepository.existsByMemberIdAndEventId(memberId, eventId)) {
                throw new ApiException(ErrorCode.INTERNAL_SERVER_ERROR);
            }
        }
        analyticsLogService.track(
                eventId,
                null,
                memberId,
                analyticsLogService.resolveVisitorUuid(null, request),
                AnalyticsActionType.EVENT_LIKE,
                null,
                request);

        long likeCount = syncEventLikesCountColumn(eventId);
        return new EventLikeResponseDto(eventId, true, likeCount);
    }

    @Override
    @Transactional
    public EventLikeResponseDto deleteEventLike(Long memberId, Long eventId) {
        if(!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }

        if(!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }

        eventLikeRepository.deleteByMemberIdAndEventId(memberId, eventId);

        long likeCount = syncEventLikesCountColumn(eventId);
        return new EventLikeResponseDto(eventId, false, likeCount);
    }

    @Override
    public Page<EventResponseDto> getLikedEvents(Long memberId, int page, int size) {
        if(!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<EventLike> likes = eventLikeRepository.findAllByMemberId(memberId, pageable);
        Map<Long, EventRole> organizersByEventId = loadOrganizersByEventId(likes.getContent());

        List<EventResponseDto> dtos = likes.getContent().stream()
                .map(like -> {
                    Event event = like.getEvent();
                    EventResponseDto dto = EventMapper.toResponseDto(event);
                    dto.setTotalBooths(eventService.countLinkedBoothsForEvent(event.getId()));
                    EventRole organizer = organizersByEventId.get(event.getId());
                    if (organizer != null) {
                        EventMapper.applyOrganizerHost(dto, organizer.getMember());
                    }
                    return dto;
                })
                .toList();

        Map<Long, Long> storedCounts = likes.getContent().stream()
                .collect(java.util.stream.Collectors.toMap(
                        like -> like.getEvent().getId(),
                        like -> like.getEvent().getCooldownViewCount() != null
                                ? like.getEvent().getCooldownViewCount()
                                : 0L,
                        (a, b) -> a));
        Map<Long, Boolean> backfilledFlags = likes.getContent().stream()
                .collect(java.util.stream.Collectors.toMap(
                        like -> like.getEvent().getId(),
                        like -> Boolean.TRUE.equals(like.getEvent().getCooldownViewCountBackfilled()),
                        (a, b) -> a));
        eventCooldownViewSyncService.enrichEventResponseDtos(dtos, storedCounts, backfilledFlags);

        return new org.springframework.data.domain.PageImpl<>(
                dtos, pageable, likes.getTotalElements());
    }

    private Map<Long, EventRole> loadOrganizersByEventId(List<EventLike> likes) {
        List<Long> eventIds = likes.stream()
                .map(l -> l.getEvent().getId())
                .distinct()
                .toList();
        if (eventIds.isEmpty()) {
            return Map.of();
        }
        List<EventRole> organizers = eventRoleRepository.findByEventIdInAndRoleWithMember(
                eventIds, EventRoleType.ORGANIZER);
        return EventMapper.indexOrganizersByEventId(organizers);
    }
}
