package CS.back.domain.board.controller;

import CS.back.domain.board.dto.BoardResponseDto;
import CS.back.domain.board.service.BoardService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/boards")
@RequiredArgsConstructor
public class BoardController {

    private final BoardService boardService;

    // 게시물 등록
    @PreAuthorize("@auth.isAdmin(#memberId)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<BoardResponseDto>> createBoard(
            @AuthenticationPrincipal Long memberId,
            @RequestPart("userData") String boardJson,
            @RequestPart(value = "mediaFiles", required = false) List<MultipartFile> mediaFiles,
            @RequestPart(value = "titleImage", required = false) MultipartFile titleImageFile) {

        BoardResponseDto response = boardService.createBoard(boardJson, titleImageFile, mediaFiles, memberId).join();
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, response);
    }

    //게시물 수정
    @PreAuthorize("@auth.isAdmin(#memberId)")
    @PutMapping(value = "/{boardId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Object>> updateBoard(
            @PathVariable Long boardId,
            @AuthenticationPrincipal Long memberId,
            @RequestPart("userData") String boardJson,
            @RequestPart(value = "mediaFiles", required = false) List<MultipartFile> mediaFiles,
            @RequestPart(value = "titleImage", required = false) MultipartFile titleImageFile) {

        CompletableFuture<BoardResponseDto> updatedBoard = boardService.updateBoard(boardId, boardJson, titleImageFile, mediaFiles, memberId);
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, updatedBoard);
    }

    //게시물 삭제
    @PreAuthorize("@auth.isAdmin(#memberId)")
    @DeleteMapping("/{boardId}")
    public ResponseEntity<ApiResponse<Object>> deleteBoard(
            @PathVariable Long boardId,
            @AuthenticationPrincipal Long memberId) {
        boardService.deleteBoard(boardId, memberId);
        return ApiResponse.toResponseEntity(SuccessCode.RESOURCE_DELETED, null);
    }

    //단일 게시물 조회
    @GetMapping("/{boardId}")
    public ResponseEntity<ApiResponse<BoardResponseDto>> getBoard(
            @PathVariable Long boardId) {
        BoardResponseDto board = boardService.getBoard(boardId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, board);
    }

    //부스별 게시물 조회
    @GetMapping("/booths/{boothId}")
    public ResponseEntity<ApiResponse<Optional<List<BoardResponseDto>>>> getBooths(
            @PathVariable Long boothId) {
        Optional<List<BoardResponseDto>> boards = boardService.getBoardsByBoothId(boothId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, boards);
    }

    //이벤트별 게시물 조회
    @GetMapping("/events/{eventId}")
    public ResponseEntity<ApiResponse<Optional<List<BoardResponseDto>>>> getEvents(
            @PathVariable Long eventId) {
        Optional<List<BoardResponseDto>> boards = boardService.getBoardsByEventId(eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, boards);
    }
}
