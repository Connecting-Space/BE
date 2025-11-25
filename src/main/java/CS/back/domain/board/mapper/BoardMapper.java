package CS.back.domain.board.mapper;

import CS.back.domain.board.dto.BoardResponseDto;
import CS.back.domain.board.entity.Board;
import CS.back.domain.board.entity.BoardDocument;
import CS.back.domain.event.dto.CreateRequestDto;
import CS.back.domain.event.entity.Event;
import lombok.experimental.UtilityClass;

@UtilityClass
public class BoardMapper {

    /**
     * 단일 게시물 상세 정보 반환용
     */
    public static BoardResponseDto toResponseDto(Board board, BoardDocument document) {
        BoardResponseDto dto = new BoardResponseDto();
        dto.setId(board.getId());
        dto.setTitle(document.getTitle());
        dto.setTitleImage(document.getTitleImage());
        dto.setDescription(document.getDescription());
        dto.setTag(board.getTag());
        dto.setAuthorName(board.getAuthor().getName());
        dto.setContents(document.getContents());
        return dto;
    }
}
