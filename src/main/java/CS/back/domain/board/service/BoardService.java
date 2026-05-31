package CS.back.domain.board.service;

import CS.back.domain.board.dto.BoardResponseDto;
import CS.back.domain.board.entity.BoardScope;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.springframework.web.multipart.MultipartFile;

public interface BoardService {
    CompletableFuture<BoardResponseDto> createBoardForBooth(String boardJson, MultipartFile titleImageFile,
                                                    List<MultipartFile> mediaFiles, Long memberId, Long boothId);

    CompletableFuture<BoardResponseDto> createBoardForEvent(String boardJson, MultipartFile titleImageFile,
                                                            List<MultipartFile> mediaFiles, Long memberId, Long eventId, BoardScope scope);

    CompletableFuture<BoardResponseDto> updateBoard(Long boardId, String boardJson, MultipartFile newTitleImage,
                                                    List<MultipartFile> mediaFiles, Long memberId);

    BoardResponseDto getBoard(Long boardId, Long memberId);

    CompletableFuture<Void> deleteBoard(Long boardId, Long memberId);

    BoardResponseDto setBoardPublic(Long boardId, boolean isPublic);

    Optional<List<BoardResponseDto>> getBoardsByBoothId(Long boothId, Long memberId);

    Optional<List<BoardResponseDto>> getBoardsByEventIdAndScope(Long eventId, BoardScope scope, Long memberId);

    /**
     * 이벤트 삭제 등 시스템 작업용 — 이벤트에 매달린 게시글 MySQL 행(orphanRemoval), Mongo {@code BoardDocument},
     * {@code board_images/{boardId}/} S3 객체를 정리합니다. 권한 검사 없음.
     */
    void deleteAllBoardsForEvent(Long eventId);

    /**
     * 부스 삭제 시 — 부스에 매달린 게시글·댓글(BOARD 대상)·Mongo·S3 정리. 권한 검사 없음.
     */
    void deleteAllBoardsForBooth(Long boothId);
}
