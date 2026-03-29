package CS.back.domain.eventLike.service;

import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.mapper.EventMapper;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.eventLike.dto.EventLikeResponseDto;
import CS.back.domain.eventLike.entity.EventLike;
import CS.back.domain.eventLike.repository.EventLikeRepository;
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

@Service
@RequiredArgsConstructor
public class EventLikeServiceImpl implements EventLikeService {
    private final EventLikeRepository eventLikeRepository;
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;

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

        long likeCount = eventLikeRepository.countByEventId(eventId);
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

        long likeCount = eventLikeRepository.countByEventId(eventId);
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

        return eventLikeRepository.findAllByMemberId(memberId, pageable)
                .map(eventLike -> EventMapper.toResponseDto(eventLike.getEvent()));
    }
}
