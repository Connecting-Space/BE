package CS.back.domain.board.dto;

import CS.back.domain.board.entity.BoardDocument;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BoardCreateRequestDto {

    private String title;
    /** null·false면 미고정 */
    private Boolean pinned;
    /**
     * 이벤트 공지(EVENT_NOTICE)만 적용. null이면 댓글 허용(true). false면 댓글 비허용.
     */
    private Boolean commentsEnabled;
    private List<BoardDocument.ContentDto> contents; // 본문 구성 (Text/File 등)
}
