package CS.back.domain.boothLike.dto;

import CS.back.domain.booth.dto.BoothResponseDto;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class LikedBoothItemDto {
    private BoothResponseDto booth;
    private Long eventId;
    private String eventTitle;
}
