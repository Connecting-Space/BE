package CS.back.domain.board.controller;

import CS.back.domain.board.dto.BoardResponseDto;
import CS.back.domain.board.entity.BoardScope;
import CS.back.domain.board.entity.Board;
import CS.back.domain.board.repository.BoardRepository;
import CS.back.domain.board.service.BoardService;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Optional;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;


//게시물 성격: 부스 운영자 공지사항, 이벤트 주최자 공지사항, 이벤트 자유게시판
@RestController
@RequiredArgsConstructor
public class BoardController {

    private final BoardService boardService;
    private final AnalyticsLogService analyticsLogService;
    private final BoardRepository boardRepository;

    //부스 운영자 공지사항 작성
    @PostMapping("/api/booths/{boothId}/boards")
    @PreAuthorize("@boothRoleAuth.isBoothOwner(#memberId, #boothId)")
    public ResponseEntity<ApiResponse<BoardResponseDto>> createBoard(
        @AuthenticationPrincipal Long memberId,
        @RequestPart("userData") String boardJson,
        @PathVariable("boothId") Long boothId,
        @RequestPart(value = "mediaFiles", required = false) List<MultipartFile> mediaFiles,
        @RequestPart(value = "titleImage", required = false) MultipartFile titleImageFile) {

        BoardResponseDto response = boardService.createBoardForBooth(boardJson, titleImageFile, mediaFiles, memberId, boothId).join();
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    //이벤트 주최자 공지사항 작성
    @PostMapping("/api/events/{eventId}/notice/boards")
    @PreAuthorize("@eventRoleAuth.hasOrganizerRole(#memberId, #eventId) or @eventRoleAuth.hasStaffRole(#memberId, #eventId)")
    public ResponseEntity<ApiResponse<BoardResponseDto>> createEventNoticeBoard(
        @AuthenticationPrincipal Long memberId,
        @RequestPart("userData") String boardJson,
        @PathVariable("eventId") Long eventId,
        @RequestPart(value = "mediaFiles", required = false) List<MultipartFile> mediaFiles,
        @RequestPart(value = "titleImage", required = false) MultipartFile titleImageFile) {

        BoardResponseDto response = boardService.createBoardForEvent(boardJson, titleImageFile, mediaFiles, memberId, eventId, BoardScope.EVENT_NOTICE).join();
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    //이벤트 자유게시판 작성
    @PostMapping("/api/events/{eventId}/free/boards")
    public ResponseEntity<ApiResponse<BoardResponseDto>> createEventFreeBoard(
        @AuthenticationPrincipal Long memberId,
        @RequestPart("userData") String boardJson,
        @PathVariable("eventId") Long eventId,
        @RequestPart(value = "mediaFiles", required = false) List<MultipartFile> mediaFiles,
        @RequestPart(value = "titleImage", required = false) MultipartFile titleImageFile) {

        BoardResponseDto response = boardService.createBoardForEvent(boardJson, titleImageFile, mediaFiles, memberId, eventId, BoardScope.EVENT_FREE).join();
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    //모든 게시물에 해당하는 업데이트
    @PutMapping(value = "/api/boards/{boardId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<BoardResponseDto>> updateBoard(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boardId,
            @RequestPart("userData") String boardJson,
            @RequestPart(value = "mediaFiles", required = false) List<MultipartFile> mediaFiles,
            @RequestPart(value = "titleImage", required = false) MultipartFile titleImageFile) {
        BoardResponseDto response = boardService.updateBoard(boardId, boardJson, titleImageFile, mediaFiles, memberId).join();
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    //모든 게시물에 해당하는 삭제
    @DeleteMapping("/api/boards/{boardId}")
    public ResponseEntity<ApiResponse<BoardResponseDto>> deleteBoard(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boardId) {
        boardService.deleteBoard(boardId, memberId).join();
        return ApiResponse.toResponseEntity(SuccessCode.RESOURCE_DELETED, null);
    }

    //부스 운영자가 올린 게시물들 조회
    @GetMapping("/api/booths/{boothId}/boards")
    public ResponseEntity<ApiResponse<Optional<List<BoardResponseDto>>>> getBoardsByBoothId(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId) {
        Optional<List<BoardResponseDto>> response = boardService.getBoardsByBoothId(boothId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    //이벤트 주최자가 올린 공지사항 게시물들 조회
    @GetMapping("/api/events/{eventId}/notice/boards")
    public ResponseEntity<ApiResponse<Optional<List<BoardResponseDto>>>> getEventNoticeBoardsByEventId(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId) {
        Optional<List<BoardResponseDto>> response = boardService.getBoardsByEventIdAndScope(eventId, BoardScope.EVENT_NOTICE);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    //이벤트 자유게시판 게시물들 조회
    @GetMapping("/api/events/{eventId}/free/boards")
    public ResponseEntity<ApiResponse<Optional<List<BoardResponseDto>>>> getEventFreeBoardsByEventId(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId) {
        Optional<List<BoardResponseDto>> response = boardService.getBoardsByEventIdAndScope(eventId, BoardScope.EVENT_FREE);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

     //게시물 단건 조회
    @GetMapping("/api/boards/{boardId}")
    public ResponseEntity<ApiResponse<BoardResponseDto>> getBoardById(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boardId,
            @RequestParam(value = "source", required = false) String source,
            HttpServletRequest request) {
        BoardResponseDto response = boardService.getBoard(boardId);
        if (!"dashboard".equalsIgnoreCase(source)) {
            Board board = boardRepository.findByIdWithBoothOwnerAndEvent(boardId).orElse(null);
            Long eventId = null;
            Long boothId = null;
            if (board != null) {
                if (board.getEvent() != null) {
                    eventId = board.getEvent().getId();
                }
                if (board.getBooth() != null) {
                    boothId = board.getBooth().getId();
                    if (eventId == null) {
                        eventId = board.getBooth().getEvents().stream().findFirst().map(e -> e.getId()).orElse(null);
                    }
                }
            }
            analyticsLogService.track(
                    eventId,
                    boothId,
                    memberId,
                    analyticsLogService.resolveVisitorUuid(null, request),
                    AnalyticsActionType.BOARD_VIEW,
                    String.valueOf(boardId),
                    request);
        }
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }
}
