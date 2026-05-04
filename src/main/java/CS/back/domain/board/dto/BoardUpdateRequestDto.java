package CS.back.domain.board.dto;

import CS.back.domain.board.entity.BoardDocument;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BoardUpdateRequestDto {
    private String title;
    /** null이면 기존 고정 여부 유지 */
    private Boolean pinned;
    /** 이벤트 공지만. null이면 기존 값 유지 */
    private Boolean commentsEnabled;
    private List<BoardDocument.ContentDto> contents;
}
