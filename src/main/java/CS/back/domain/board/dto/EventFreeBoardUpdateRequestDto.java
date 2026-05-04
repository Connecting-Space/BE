package CS.back.domain.board.dto;

import CS.back.domain.board.entity.BoardDocument;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * 이벤트 자유게시판 전용 수정 요청 — 고정(pinned) 없음 (운영 정책).
 */
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class EventFreeBoardUpdateRequestDto {

    private String title;
    private List<BoardDocument.ContentDto> contents;
}
