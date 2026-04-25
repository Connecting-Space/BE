package CS.back.domain.eventBookmark.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EventBookmarkResponseDto {
    private Long eventId;
    private boolean bookmarked;
    private long bookmarkCount;
}
