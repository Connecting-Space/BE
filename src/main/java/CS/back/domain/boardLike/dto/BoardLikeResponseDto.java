package CS.back.domain.boardLike.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class BoardLikeResponseDto {
    private Long boardId;
    private boolean liked;
    private long likeCount;
}
