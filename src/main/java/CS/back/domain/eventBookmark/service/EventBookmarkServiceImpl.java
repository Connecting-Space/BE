package CS.back.domain.eventBookmark.service;

import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleType;
import CS.back.domain.event.mapper.EventMapper;
import CS.back.domain.event.service.EventCooldownViewSyncService;
import CS.back.domain.event.service.EventService;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.eventBookmark.dto.EventBookmarkResponseDto;
import CS.back.domain.eventBookmark.entity.EventBookmark;
import CS.back.domain.eventBookmark.repository.EventBookmarkRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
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
public class EventBookmarkServiceImpl implements EventBookmarkService {

    private final EventBookmarkRepository eventBookmarkRepository;
    private final EventRepository eventRepository;
    private final EventRoleRepository eventRoleRepository;
    private final MemberRepository memberRepository;
    private final EventService eventService;
    private final EventCooldownViewSyncService eventCooldownViewSyncService;

    @Override
    @Transactional
    public EventBookmarkResponseDto createBookmark(Long memberId, Long eventId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        EventBookmark bookmark = new EventBookmark(event, member);

        try {
            eventBookmarkRepository.saveAndFlush(bookmark);
        } catch (DataIntegrityViolationException e) {
            if (!eventBookmarkRepository.existsByMemberIdAndEventId(memberId, eventId)) {
                throw new ApiException(ErrorCode.INTERNAL_SERVER_ERROR);
            }
        }

        long bookmarkCount = eventBookmarkRepository.countByEventId(eventId);
        return new EventBookmarkResponseDto(eventId, true, bookmarkCount);
    }

    @Override
    @Transactional
    public EventBookmarkResponseDto deleteBookmark(Long memberId, Long eventId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }

        if (!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }

        eventBookmarkRepository.deleteByMemberIdAndEventId(memberId, eventId);

        long bookmarkCount = eventBookmarkRepository.countByEventId(eventId);
        return new EventBookmarkResponseDto(eventId, false, bookmarkCount);
    }

    @Override
    public Page<EventResponseDto> getBookmarkedEvents(Long memberId, int page, int size) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<EventBookmark> bookmarks = eventBookmarkRepository.findAllByMemberId(memberId, pageable);
        Map<Long, EventRole> organizersByEventId = loadOrganizersByEventId(bookmarks.getContent());

        List<EventResponseDto> dtos = bookmarks.getContent().stream()
                .map(bookmark -> {
                    Event event = bookmark.getEvent();
                    EventResponseDto dto = EventMapper.toResponseDto(event);
                    dto.setTotalBooths(eventService.countLinkedBoothsForEvent(event.getId()));
                    EventRole organizer = organizersByEventId.get(event.getId());
                    if (organizer != null) {
                        EventMapper.applyOrganizerHost(dto, organizer.getMember());
                    }
                    return dto;
                })
                .toList();

        Map<Long, Long> storedCounts = bookmarks.getContent().stream()
                .collect(java.util.stream.Collectors.toMap(
                        b -> b.getEvent().getId(),
                        b -> b.getEvent().getCooldownViewCount() != null
                                ? b.getEvent().getCooldownViewCount()
                                : 0L,
                        (a, b) -> a));
        Map<Long, Boolean> backfilledFlags = bookmarks.getContent().stream()
                .collect(java.util.stream.Collectors.toMap(
                        b -> b.getEvent().getId(),
                        b -> Boolean.TRUE.equals(b.getEvent().getCooldownViewCountBackfilled()),
                        (a, b) -> a));
        eventCooldownViewSyncService.enrichEventResponseDtos(dtos, storedCounts, backfilledFlags);

        return new org.springframework.data.domain.PageImpl<>(
                dtos, pageable, bookmarks.getTotalElements());
    }

    private Map<Long, EventRole> loadOrganizersByEventId(List<EventBookmark> bookmarks) {
        List<Long> eventIds = bookmarks.stream()
                .map(b -> b.getEvent().getId())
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
