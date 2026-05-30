package CS.back.domain.boardLike.dto;

import CS.back.domain.board.dto.BoardResponseDto;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class LikedBoardItemDto {
    private BoardResponseDto board;
    /** EVENT_NOTICE | EVENT_FREE | BOOTH */
    private String kind;
    private Long eventId;
    private Long boothId;
    private String eventTitle;
    private String boothTitle;
}
