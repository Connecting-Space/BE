package CS.back.domain.boardLike.service;

import CS.back.domain.board.dto.BoardResponseDto;
import CS.back.domain.board.entity.Board;
import CS.back.domain.board.entity.BoardScope;
import CS.back.domain.board.repository.BoardRepository;
import CS.back.domain.board.service.BoardService;
import CS.back.domain.boardLike.dto.BoardLikeResponseDto;
import CS.back.domain.boardLike.dto.BoardLikeStatusDto;
import CS.back.domain.boardLike.dto.LikedBoardItemDto;
import CS.back.domain.boardLike.entity.BoardLike;
import CS.back.domain.boardLike.repository.BoardLikeRepository;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.event.entity.Event;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BoardLikeServiceImpl implements BoardLikeService {

    private final BoardLikeRepository boardLikeRepository;
    private final BoardRepository boardRepository;
    private final BoardService boardService;
    private final MemberRepository memberRepository;

    @Override
    @Transactional
    public BoardLikeResponseDto createBoardLike(Long memberId, Long boardId) {
        if (memberId == null || !memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }

        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOARD_NOT_FOUND));

        if (boardLikeRepository.existsByMemberIdAndBoardId(memberId, boardId)) {
            long likeCount = effectiveLikeCount(board);
            return new BoardLikeResponseDto(boardId, true, likeCount);
        }

        boardLikeRepository.saveAndFlush(new BoardLike(board, memberRepository.getReferenceById(memberId)));
        board.increaseLikesCount();
        boardRepository.save(board);

        long likeCount = effectiveLikeCount(board);
        return new BoardLikeResponseDto(boardId, true, likeCount);
    }

    @Override
    @Transactional
    public BoardLikeResponseDto deleteBoardLike(Long memberId, Long boardId) {
        if (memberId == null || !memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }

        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOARD_NOT_FOUND));

        if (boardLikeRepository.existsByMemberIdAndBoardId(memberId, boardId)) {
            boardLikeRepository.deleteByMemberIdAndBoardId(memberId, boardId);
            board.decreaseLikesCount();
            boardRepository.save(board);
        }

        long likeCount = effectiveLikeCount(boardRepository.findById(boardId).orElse(board));
        return new BoardLikeResponseDto(boardId, false, likeCount);
    }

    @Override
    @Transactional(readOnly = true)
    public BoardLikeStatusDto getStatus(Long memberId, Long boardId) {
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOARD_NOT_FOUND));

        long likeCount = effectiveLikeCount(board);
        boolean liked =
                memberId != null && boardLikeRepository.existsByMemberIdAndBoardId(memberId, boardId);
        return new BoardLikeStatusDto(liked, likeCount);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LikedBoardItemDto> getLikedBoards(Long memberId, int page, int size) {
        if (memberId == null || !memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        Pageable pageable = PageRequest.of(page, size);
        Page<BoardLike> likes = boardLikeRepository.findAllByMemberIdWithBoard(memberId, pageable);
        return likes.map(like -> toLikedBoardItem(like, memberId));
    }

    private LikedBoardItemDto toLikedBoardItem(BoardLike like, Long memberId) {
        Board board = like.getBoard();
        BoardResponseDto boardDto = boardService.getBoard(board.getId(), memberId);
        BoardScope scope = board.getScope();
        String kind = scope != null ? scope.name() : "BOOTH";
        Event event = board.getEvent();
        Booth booth = board.getBooth();
        Long eventId = event != null ? event.getId() : null;
        Long boothId = booth != null ? booth.getId() : null;
        String eventTitle = event != null ? event.getTitle() : null;
        String boothTitle = booth != null ? booth.getTitle() : null;
        return LikedBoardItemDto.builder()
                .board(boardDto)
                .kind(kind)
                .eventId(eventId)
                .boothId(boothId)
                .eventTitle(eventTitle)
                .boothTitle(boothTitle)
                .build();
    }

    private static long effectiveLikeCount(Board board) {
        Integer n = board.getLikesCount();
        return n != null ? n.longValue() : 0L;
    }
}
