package CS.back.domain.boardLike.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class BoardLikeStatusDto {
    private boolean liked;
    private long likeCount;
}
