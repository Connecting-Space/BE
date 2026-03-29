package CS.back.domain.eventLike.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EventLikeResponseDto {
    private Long eventId;
    private boolean liked;
    private long likeCount;
}
