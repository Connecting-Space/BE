package CS.back.domain.boothLike.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class BoothLikeResponseDto {
    private Long boothId;
    private boolean liked;
    private long likeCount;
}
