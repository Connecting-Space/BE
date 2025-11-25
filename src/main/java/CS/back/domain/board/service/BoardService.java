package CS.back.domain.board.service;

import CS.back.domain.board.dto.BoardResponseDto;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.springframework.web.multipart.MultipartFile;

public interface BoardService {
    CompletableFuture<BoardResponseDto> createBoard(String boardJson, MultipartFile titleImageFile,
                                                    List<MultipartFile> mediaFiles, Long memberId);

    CompletableFuture<BoardResponseDto> updateBoard(Long boardId, String boardJson, MultipartFile newTitleImage,
                                                    List<MultipartFile> mediaFiles, Long memberId);

    BoardResponseDto getBoard(Long boardId);

    CompletableFuture<Void> deleteBoard(Long boardId, Long memberId);

    Optional<List<BoardResponseDto>> getBoardsByBoothId(Long boothId);

    Optional<List<BoardResponseDto>> getBoardsByEventId(Long eventId);
}
