package CS.back.domain.board.mapper;

import CS.back.domain.board.dto.BoardResponseDto;
import CS.back.domain.board.entity.Board;
import CS.back.domain.board.entity.BoardDocument;
import CS.back.domain.member.entity.Member;
import lombok.experimental.UtilityClass;

@UtilityClass
public class BoardMapper {

    /**
     * 단일 게시물 상세 정보 반환용 (트랜잭션/영속성 컨텍스트 안에서 호출)
     */
    public static BoardResponseDto toResponseDto(Board board, BoardDocument document) {
        return toResponseDto(board, document, null);
    }

    /**
     * {@code author}가 있으면 그걸로 작성자 필드를 채움.
     * 비동기 콜백 등에서 Board가 detached 된 뒤에는 LAZY {@code board.getAuthor()} 대신 이 오버로드를 사용.
     */
    public static BoardResponseDto toResponseDto(Board board, BoardDocument document, Member author) {
        BoardResponseDto dto = new BoardResponseDto();
        dto.setId(board.getId());
        dto.setTitle(document.getTitle());
        dto.setTitleImage(document.getTitleImage());
        dto.setDescription(document.getDescription());
        dto.setTag(board.getTag());
        Member resolved = author != null ? author : board.getAuthor();
        dto.setAuthorName(resolved.getName());
        dto.setAuthorProfileImageUrl(resolved.getProfileImageUrl());
        dto.setContents(document.getContents());
        return dto;
    }
}
