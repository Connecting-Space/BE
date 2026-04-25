package CS.back.domain.board.dto;

import CS.back.domain.board.entity.BoardDocument;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BoardResponseDto {
    private Long id;
    private String title;
    private String titleImage;
    private String description;
    private String tag;
    private String authorName;
    private String authorProfileImageUrl;
    private List<BoardDocument.ContentDto> contents;
}
