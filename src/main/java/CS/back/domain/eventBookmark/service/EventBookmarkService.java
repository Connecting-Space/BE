package CS.back.domain.eventBookmark.service;

import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.eventBookmark.dto.EventBookmarkResponseDto;
import org.springframework.data.domain.Page;

public interface EventBookmarkService {
    EventBookmarkResponseDto createBookmark(Long memberId, Long eventId);

    EventBookmarkResponseDto deleteBookmark(Long memberId, Long eventId);

    Page<EventResponseDto> getBookmarkedEvents(Long memberId, int page, int size);
}
