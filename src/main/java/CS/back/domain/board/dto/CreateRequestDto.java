package CS.back.domain.board.dto;

import CS.back.domain.board.entity.BoardDocument;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateRequestDto {

    private String title;
    private String description;
    private String tag;
    private List<BoardDocument.ContentDto> contents; // 본문 구성 (Text/File 등)

    private Long boothId;
    private Long eventId;
}
