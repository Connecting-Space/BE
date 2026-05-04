package CS.back.domain.boardLike.service;

import CS.back.domain.boardLike.dto.BoardLikeResponseDto;
import CS.back.domain.boardLike.dto.BoardLikeStatusDto;

public interface BoardLikeService {
    BoardLikeResponseDto createBoardLike(Long memberId, Long boardId);

    BoardLikeResponseDto deleteBoardLike(Long memberId, Long boardId);

    BoardLikeStatusDto getStatus(Long memberId, Long boardId);
}
