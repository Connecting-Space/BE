package CS.back.domain.eventLike.service;

import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.eventLike.dto.EventLikeResponseDto;
import org.springframework.data.domain.Page;

public interface EventLikeService {
    EventLikeResponseDto createEventLike(Long memberId, Long eventId);
    EventLikeResponseDto deleteEventLike(Long memberId, Long eventId);
    Page<EventResponseDto> getLikedEvents(Long memberId, int page, int size);
}
