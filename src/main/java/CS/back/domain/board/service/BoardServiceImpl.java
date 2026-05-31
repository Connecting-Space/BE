package CS.back.domain.board.service;

import CS.back.domain.board.dto.BoardResponseDto;
import CS.back.domain.board.dto.BoardCreateRequestDto;
import CS.back.domain.board.dto.BoardUpdateRequestDto;
import CS.back.domain.board.dto.EventFreeBoardCreateRequestDto;
import CS.back.domain.board.dto.EventFreeBoardUpdateRequestDto;
import CS.back.domain.board.entity.Board;
import CS.back.domain.board.entity.BoardDocument;
import CS.back.domain.board.entity.BoardScope;
import CS.back.domain.board.mapper.BoardMapper;
import CS.back.domain.board.repository.BoardMongoRepository;
import CS.back.domain.board.repository.BoardRepository;
import CS.back.domain.boardLike.repository.BoardLikeRepository;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.service.EventRoleService;
import CS.back.domain.comment.repository.CommentRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.entity.TargetType;
import CS.back.global.S3.S3UploadUtil;
import CS.back.global.S3.service.S3AsyncService;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import org.bson.types.ObjectId;
import java.util.concurrent.CompletableFuture;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class BoardServiceImpl implements BoardService {

    private final MemberRepository memberRepository;
    private final BoardRepository boardRepository;
    private final EventRepository eventRepository;
    private final EventRoleService eventRoleService;
    private final BoothRepository boothRepository;
    private final CommentRepository commentRepository;
    private final BoardMongoRepository boardMongoRepository;
    private final BoardLikeRepository boardLikeRepository;
    private final AnalyticsLogRepository analyticsLogRepository;
    private final ObjectMapper objectMapper;
    private final S3AsyncService s3AsyncService;

    /**
     * 부스 운영자가 게시물 생성
     */
    @Override
    @Transactional
    public CompletableFuture<BoardResponseDto> createBoardForBooth(
            String boardJson, MultipartFile titleImageFile,
            List<MultipartFile> mediaFiles, Long memberId, Long boothId) {

        try {
            BoardCreateRequestDto requestDto = objectMapper.readValue(boardJson, BoardCreateRequestDto.class);
            Member member = memberRepository.findById(memberId)
                    .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

            // 1. Mongo _id만 메모리에서 부여 (DB insert는 업로드 완료 후 1회 — 중복 mysqlId 방지)
            BoardDocument boardDocument = buildBoardDocumentForCreate(requestDto);

            // 2. MySQL Board 생성 및 부모와 연관 설정
            Board board = createAndAssociateForBooth(boardDocument, member, requestDto, boothId);

            // 3. S3 업로드 (비동기)
            CompletableFuture<List<String>> uploadFuture =
                    (mediaFiles != null && !mediaFiles.isEmpty())
                            ? uploadMediaFilesToS3(mediaFiles, board.getId())
                            : CompletableFuture.completedFuture(Collections.emptyList());

            CompletableFuture<String> titleImageFuture =
                    (titleImageFile != null && !titleImageFile.isEmpty())
                            ? s3AsyncService.uploadFile(
                            S3UploadUtil.buildObjectKey("board_images/" + board.getId(), titleImageFile),
                            titleImageFile.getBytes(),
                            titleImageFile.getContentType())
                            : CompletableFuture.completedFuture(null);

            // 4. 모든 업로드 완료 후 MongoDB 최종 업데이트 (Race Condition 방지)
            return CompletableFuture.allOf(uploadFuture, titleImageFuture)
                    .handle((v, ex) -> {
                        if (ex != null) {
                            throw new RuntimeException("파일 업로드 중 오류 발생", ex);
                        }
                        return null;
                    })
                    .thenApply(v -> {
                        List<String> uploadedUrls = uploadFuture.join();
                        String titleImageUrl = titleImageFuture.join();

                        // 업로드된 파일명과 MongoDB contents 매핑
                        if (mediaFiles != null && !mediaFiles.isEmpty()) {
                            for (int i = 0; i < mediaFiles.size(); i++) {
                                String originalName = mediaFiles.get(i).getOriginalFilename();
                                String s3Url = uploadedUrls.get(i);
                                boardDocument.getContents().forEach(content -> {
                                    if ("File".equals(content.getType()) && content.getValue().equals(originalName)) {
                                        content.setValue(s3Url);
                                    }
                                });
                            }
                        }

                        // MongoDB 최초·유일 저장 (mysqlId + titleImage 반영)
                        boardDocument.setMysqlId(board.getId());
                        boardDocument.setTitleImage(titleImageUrl);
                        boardMongoRepository.save(boardDocument);

                        return BoardMapper.toResponseDto(board, boardDocument, member);
                    });

        } catch (IOException e) {
            throw new RuntimeException("게시물 생성 중 오류 발생: " + e.getMessage(), e);
        }
    }

    /**
     * 이벤트에서 게시물 생성 (이벤트 공지사항, 이벤트 자유게시판)
     */
    @Override
    @Transactional
    public CompletableFuture<BoardResponseDto> createBoardForEvent(
            String boardJson, MultipartFile titleImageFile,
            List<MultipartFile> mediaFiles, Long memberId, Long eventId, BoardScope scope) {

        if(scope == null) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }

        if((scope != BoardScope.EVENT_NOTICE && scope != BoardScope.EVENT_FREE)) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }

        try {
            Member member = memberRepository.findById(memberId)
                    .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

            final BoardDocument boardDocument;
            final Board board;

            if (scope == BoardScope.EVENT_FREE) {
                EventFreeBoardCreateRequestDto requestDto =
                        objectMapper.readValue(boardJson, EventFreeBoardCreateRequestDto.class);
                boardDocument = buildBoardDocumentForCreate(requestDto.getTitle(), requestDto.getContents());
                board = createAndAssociateForEvent(boardDocument, member, false, eventId, scope, true);
            } else {
                BoardCreateRequestDto requestDto = objectMapper.readValue(boardJson, BoardCreateRequestDto.class);
                boardDocument = buildBoardDocumentForCreate(requestDto);
                boolean noticeComments =
                        requestDto.getCommentsEnabled() == null
                                || Boolean.TRUE.equals(requestDto.getCommentsEnabled());
                board = createAndAssociateForEvent(
                        boardDocument,
                        member,
                        Boolean.TRUE.equals(requestDto.getPinned()),
                        eventId,
                        scope,
                        noticeComments);
            }

            // 3. S3 업로드 (비동기)
            CompletableFuture<List<String>> uploadFuture =
                    (mediaFiles != null && !mediaFiles.isEmpty())
                            ? uploadMediaFilesToS3(mediaFiles, board.getId())
                            : CompletableFuture.completedFuture(Collections.emptyList());

            CompletableFuture<String> titleImageFuture =
                    (titleImageFile != null && !titleImageFile.isEmpty())
                            ? s3AsyncService.uploadFile(
                            S3UploadUtil.buildObjectKey("board_images/" + board.getId(), titleImageFile),
                            titleImageFile.getBytes(),
                            titleImageFile.getContentType())
                            : CompletableFuture.completedFuture(null);

            // 4. 모든 업로드 완료 후 MongoDB 최종 업데이트 (Race Condition 방지)
            return CompletableFuture.allOf(uploadFuture, titleImageFuture)
                    .handle((v, ex) -> {
                        if (ex != null) {
                            throw new RuntimeException("파일 업로드 중 오류 발생", ex);
                        }
                        return null;
                    })
                    .thenApply(v -> {
                        List<String> uploadedUrls = uploadFuture.join();
                        String titleImageUrl = titleImageFuture.join();

                        // 업로드된 파일명과 MongoDB contents 매핑
                        if (mediaFiles != null && !mediaFiles.isEmpty()) {
                            for (int i = 0; i < mediaFiles.size(); i++) {
                                String originalName = mediaFiles.get(i).getOriginalFilename();
                                String s3Url = uploadedUrls.get(i);
                                boardDocument.getContents().forEach(content -> {
                                    if ("File".equals(content.getType()) && content.getValue().equals(originalName)) {
                                        content.setValue(s3Url);
                                    }
                                });
                            }
                        }

                        // MongoDB 최초·유일 저장
                        boardDocument.setMysqlId(board.getId());
                        boardDocument.setTitleImage(titleImageUrl);
                        boardMongoRepository.save(boardDocument);

                        return BoardMapper.toResponseDto(board, boardDocument, member);
                    });

        } catch (IOException e) {
            throw new RuntimeException("게시물 생성 중 오류 발생: " + e.getMessage(), e);
        }
    }

    /**
     * 게시물 수정
     */
    @Override
    @Transactional
    public CompletableFuture<BoardResponseDto> updateBoard(
            Long boardId, String boardJson,
            MultipartFile newTitleImage,
            List<MultipartFile> newMediaFiles, Long memberId) {

        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOARD_NOT_FOUND));

        validateAuthScope(memberId, board);
        boardLikeRepository.deleteByBoard_Id(boardId);

        // 비동기 콜백에서 LAZY proxy(board.getAuthor())를 직접 참조하면 세션 종료 후
        // LazyInitializationException 이 발생할 수 있으므로, 작성자 엔티티를 즉시 로드해 둔다.
        final Long boardAuthorId = board.getAuthor().getId();
        final Member boardAuthor = memberRepository.findById(boardAuthorId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        try {
            BoardDocument boardDocument = boardMongoRepository.findByMysqlId(boardId)
                    .orElseThrow(() -> new ApiException(ErrorCode.BOARD_DOCUMENT_NOT_FOUND));

            // 1. 기본 데이터 수정 — 자유게시판은 pinned 필드 없음·항상 미고정
            if (board.getScope() == BoardScope.EVENT_FREE) {
                EventFreeBoardUpdateRequestDto requestDto =
                        objectMapper.readValue(boardJson, EventFreeBoardUpdateRequestDto.class);
                board.setPinned(false);
                boardRepository.saveAndFlush(board);
                boardDocument.setTitle(requestDto.getTitle());
                boardDocument.setContents(requestDto.getContents());
            } else {
                BoardUpdateRequestDto requestDto = objectMapper.readValue(boardJson, BoardUpdateRequestDto.class);
                if (requestDto.getPinned() != null) {
                    board.setPinned(requestDto.getPinned());
                }
                if (board.getScope() == BoardScope.EVENT_NOTICE && requestDto.getCommentsEnabled() != null) {
                    board.setCommentsEnabled(requestDto.getCommentsEnabled());
                }
                boardRepository.saveAndFlush(board);
                boardDocument.setTitle(requestDto.getTitle());
                boardDocument.setContents(requestDto.getContents());
            }

            // 2. 미디어 파일 교체 (여러 장)
            CompletableFuture<List<String>> mediaUploadFuture =
                    (newMediaFiles != null && !newMediaFiles.isEmpty())
                            ? uploadMediaFilesToS3(newMediaFiles, board.getId())
                            : CompletableFuture.completedFuture(List.of());

            // 3. 타이틀 이미지 교체
            CompletableFuture<String> titleImageFuture =
                    (newTitleImage != null && !newTitleImage.isEmpty())
                            ? s3AsyncService.uploadFile(
                            S3UploadUtil.buildObjectKey("board_images/" + boardId, newTitleImage),
                            newTitleImage.getBytes(),
                            newTitleImage.getContentType())
                            : CompletableFuture.completedFuture(boardDocument.getTitleImage());

            // 4. 모든 업로드 완료 후 MongoDB 업데이트
            return CompletableFuture.allOf(mediaUploadFuture, titleImageFuture)
                    .handle((v, ex) -> {
                        if (ex != null) throw new RuntimeException("파일 업로드 중 오류 발생", ex);
                        return null;
                    })
                    .thenApply(v -> {
                        List<String> uploadedUrls = mediaUploadFuture.join();
                        String titleImageUrl = titleImageFuture.join();

                        // 업로드된 파일명 매핑 (본문 내 교체)
                        if (newMediaFiles != null && !newMediaFiles.isEmpty()) {
                            for (int i = 0; i < newMediaFiles.size(); i++) {
                                String originalName = newMediaFiles.get(i).getOriginalFilename();
                                String s3Url = uploadedUrls.get(i);
                                boardDocument.getContents().forEach(content -> {
                                    if ("File".equals(content.getType()) && content.getValue().equals(originalName)) {
                                        content.setValue(s3Url);
                                    }
                                });
                            }
                        }

                        // 최종 MongoDB 업데이트
                        boardDocument.setTitleImage(titleImageUrl);
                        boardMongoRepository.save(boardDocument);

                        return BoardMapper.toResponseDto(board, boardDocument, boardAuthor);
                    });

        } catch (IOException e) {
            throw new RuntimeException("게시물 수정 중 오류 발생: " + e.getMessage(), e);
        }
    }

    /**
     * Mongo에 아직 insert 하지 않고 ObjectId만 부여. MySQL board.mongoId와 맞춘 뒤, 업로드 완료 시 1회 save.
     */
    private BoardDocument buildBoardDocumentForCreate(BoardCreateRequestDto dto) {
        return buildBoardDocumentForCreate(dto.getTitle(), dto.getContents());
    }

    private BoardDocument buildBoardDocumentForCreate(String title, List<BoardDocument.ContentDto> contents) {
        BoardDocument doc = new BoardDocument();
        doc.setId(new ObjectId().toString());
        doc.setTitle(title);
        doc.setContents(contents);
        return doc;
    }

    private Board createAndAssociateForBooth(BoardDocument doc, Member member, BoardCreateRequestDto dto, Long boothId) {
        Board board = new Board();
        board.setMongoId(doc.getId());
        board.setAuthor(member);
        board.setPinned(Boolean.TRUE.equals(dto.getPinned()));
        board.setCommentsEnabled(true);
        board.setScope(BoardScope.BOOTH);

        boardRepository.save(board); // 먼저 저장해서 ID 확보

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));
        booth.addBoard(board);

        return boardRepository.save(board);
    }

    private Board createAndAssociateForEvent(
            BoardDocument doc,
            Member member,
            boolean pinned,
            Long eventId,
            BoardScope scope,
            boolean commentsEnabled) {
        Board board = new Board();
        board.setMongoId(doc.getId());
        board.setAuthor(member);
        board.setPinned(pinned);
        board.setCommentsEnabled(commentsEnabled);
        board.setScope(scope);

        boardRepository.save(board);

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
        event.addBoard(board);

        return boardRepository.save(board);
    }


    /**
     * 게시물 상세 조회
     */
    @Override
    @Transactional(readOnly = true)
    public BoardResponseDto getBoard(Long boardId, Long memberId) {
        Board board = boardRepository.findByIdWithBoothOwnerAndEvent(boardId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOARD_NOT_FOUND));
        assertBoardVisibleToMember(board, memberId);
        BoardDocument document = boardMongoRepository.findByMysqlId(boardId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOARD_DOCUMENT_NOT_FOUND));

        return enrichBoardStats(BoardMapper.toResponseDto(board, document));
    }

    @Override
    @Transactional
    public BoardResponseDto setBoardPublic(Long boardId, boolean isPublic) {
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOARD_NOT_FOUND));
        board.setPublic(isPublic);
        boardRepository.save(board);
        BoardDocument document = boardMongoRepository.findByMysqlId(boardId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOARD_DOCUMENT_NOT_FOUND));
        return enrichBoardStats(BoardMapper.toResponseDto(board, document));
    }

    /**
     * 게시물 삭제
     */
    @Override
    @Transactional
    public CompletableFuture<Void> deleteBoard(Long boardId, Long memberId) {
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOARD_NOT_FOUND));
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        validateAuthScope(memberId, board);

        // FK 안전 삭제: board 제거 전에 자식 데이터(댓글/좋아요)를 먼저 정리
        deleteCommentsByTargetSafely(TargetType.BOARD, boardId);
        boardLikeRepository.deleteByBoard_Id(boardId);

        // S3 키를 안전하게 조회해서 final로 할당
        final List<String> fileKeys = safeListBoardMediaKeys(boardId);

        // FK 자식 정리 후 보드 본문을 직접 삭제 (clearAutomatically 이후 LAZY 프록시 접근 회피)
        boardRepository.deleteById(boardId);

        // 트랜잭션 커밋 후 외부 정리 실행
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        boardMongoRepository.deleteByMysqlId(boardId);
                    } catch (Exception e) {
                        System.err.println("Mongo 삭제 실패: " + e.getMessage());
                    }

                    if (!fileKeys.isEmpty()) {
                        s3AsyncService.deleteFiles(fileKeys)
                                .exceptionally(ex -> {
                                    System.err.println("S3 파일 삭제 실패: " + ex.getMessage());
                                    return null;
                                });
                    }

                    // 안전장치: orphanRemoval 미설정 등으로 남아있다면 폴백 삭제
                    try {
                        if (boardRepository.existsById(boardId)) {
                            // 커밋 타이밍 레이스/폴백 경로에서도 FK 충돌 방지
                            deleteCommentsByTargetSafely(TargetType.BOARD, boardId);
                            boardLikeRepository.deleteByBoard_Id(boardId);
                            boardRepository.deleteById(boardId);
                        }
                    } catch (Exception e) {
                        System.err.println("MySQL 보드 폴백 삭제 실패: " + e.getMessage());
                    }
                }
            });
        } else {
            System.err.println("TransactionSynchronization 비활성화: afterCommit 등록 불가");
        }
        return CompletableFuture.completedFuture(null);
    }

    @Override
    @Transactional
    public void deleteAllBoardsForEvent(Long eventId) {
        List<Board> boards = boardRepository.findByEvent_Id(eventId);
        if (boards.isEmpty()) {
            return;
        }

        List<Long> boardIds = boards.stream().map(Board::getId).toList();
        for (Long bid : boardIds) {
            deleteCommentsByTargetSafely(TargetType.BOARD, bid);
            boardLikeRepository.deleteByBoard_Id(bid);
        }
        Map<Long, List<String>> s3KeysByBoardId = new LinkedHashMap<>();
        for (Long id : boardIds) {
            s3KeysByBoardId.put(id, safeListBoardMediaKeys(id));
        }

        // 이벤트 컬렉션 LAZY/동등성 영향 없이 보드 본문을 직접 삭제
        boardRepository.deleteAllById(boardIds);

        Runnable cleanupBoardExternals =
                () -> {
                    for (Long boardId : boardIds) {
                        try {
                            boardMongoRepository.deleteByMysqlId(boardId);
                        } catch (Exception e) {
                            log.warn("Mongo BoardDocument 삭제 실패 boardId={}: {}", boardId, e.getMessage());
                        }
                        List<String> fileKeys = s3KeysByBoardId.getOrDefault(boardId, List.of());
                        if (!fileKeys.isEmpty()) {
                            s3AsyncService
                                    .deleteFiles(fileKeys)
                                    .exceptionally(
                                            ex -> {
                                                log.warn(
                                                        "S3 게시글 폴더 삭제 실패 boardId={}: {}",
                                                        boardId,
                                                        ex.getMessage());
                                                return null;
                                            });
                        }
                        try {
                            if (boardRepository.existsById(boardId)) {
                                boardRepository.deleteById(boardId);
                            }
                        } catch (Exception e) {
                            log.warn("MySQL Board 폴백 삭제 실패 boardId={}: {}", boardId, e.getMessage());
                        }
                    }
                };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            cleanupBoardExternals.run();
                        }
                    });
        } else {
            log.warn(
                    "deleteAllBoardsForEvent: 트랜잭션 동기화 없음 — Mongo/S3 정리를 커밋 없이 즉시 실행합니다 eventId={}",
                    eventId);
            cleanupBoardExternals.run();
        }
    }

    @Override
    @Transactional
    public void deleteAllBoardsForBooth(Long boothId) {
        List<Board> boards = boardRepository.findByBoothId(boothId);
        if (boards.isEmpty()) {
            return;
        }

        List<Long> boardIds = boards.stream().map(Board::getId).toList();
        for (Long bid : boardIds) {
            deleteCommentsByTargetSafely(TargetType.BOARD, bid);
            boardLikeRepository.deleteByBoard_Id(bid);
        }
        Map<Long, List<String>> s3KeysByBoardId = new LinkedHashMap<>();
        for (Long id : boardIds) {
            s3KeysByBoardId.put(id, safeListBoardMediaKeys(id));
        }

        // 부스 컬렉션 LAZY/동등성 영향 없이 보드 본문을 직접 삭제
        boardRepository.deleteAllById(boardIds);

        Runnable cleanupBoardExternals =
                () -> {
                    for (Long boardId : boardIds) {
                        try {
                            boardMongoRepository.deleteByMysqlId(boardId);
                        } catch (Exception e) {
                            log.warn("Mongo BoardDocument 삭제 실패 boardId={}: {}", boardId, e.getMessage());
                        }
                        List<String> fileKeys = s3KeysByBoardId.getOrDefault(boardId, List.of());
                        if (!fileKeys.isEmpty()) {
                            s3AsyncService
                                    .deleteFiles(fileKeys)
                                    .exceptionally(
                                            ex -> {
                                                log.warn(
                                                        "S3 게시글 폴더 삭제 실패 boardId={}: {}",
                                                        boardId,
                                                        ex.getMessage());
                                                return null;
                                            });
                        }
                        try {
                            if (boardRepository.existsById(boardId)) {
                                boardRepository.deleteById(boardId);
                            }
                        } catch (Exception e) {
                            log.warn("MySQL Board 폴백 삭제 실패 boardId={}: {}", boardId, e.getMessage());
                        }
                    }
                };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            cleanupBoardExternals.run();
                        }
                    });
        } else {
            log.warn(
                    "deleteAllBoardsForBooth: 트랜잭션 동기화 없음 — Mongo/S3 정리를 커밋 없이 즉시 실행합니다 boothId={}",
                    boothId);
            cleanupBoardExternals.run();
        }
    }

    private void validateAuthScope(Long memberId, Board board) {
        if (isAdminMember(memberId)) {
            return;
        }

        BoardScope scope = board.getScope();

        if(scope == null) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }

        if(scope != BoardScope.EVENT_NOTICE &&  scope != BoardScope.EVENT_FREE && scope != BoardScope.BOOTH) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }

        if(scope == BoardScope.EVENT_NOTICE) {
            Event event = board.getEvent();
            if(event == null) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }
            if(!eventRoleService.hasOrganizerRole(memberId, event.getId()) && !eventRoleService.hasStaffRole(memberId, event.getId())) {
                throw new ApiException(ErrorCode.FORBIDDEN);
            }
        } else if(scope == BoardScope.EVENT_FREE) {
            if (!board.getAuthor().getId().equals(memberId)) {
                throw new ApiException(ErrorCode.FORBIDDEN);
            }
        } else {
            // 부스 게시판은 부스 운영자만 수정 및 삭제 가능
            Booth booth = board.getBooth();
            if(booth == null) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }
            if (!board.getBooth().getOwner().getId().equals(memberId)) {
                throw new ApiException(ErrorCode.FORBIDDEN);
            }
        }
    }

    private void deleteCommentsByTargetSafely(TargetType targetType, Long targetId) {
        commentRepository.deleteRepliesByTargetTypeAndTargetId(targetType, targetId);
        commentRepository.deleteRootsByTargetTypeAndTargetId(targetType, targetId);
    }

    private List<String> safeListBoardMediaKeys(Long boardId) {
        Set<String> keys = new LinkedHashSet<>();
        String[] prefixes = new String[] {
                "board_images/" + boardId + "/",
                "board_contents/" + boardId + "/"
        };
        for (String prefix : prefixes) {
            keys.addAll(safeListFilesByPrefix(prefix));
        }
        return new ArrayList<>(keys);
    }

    private List<String> safeListFilesByPrefix(String folderPath) {
        try {
            List<String> keys = s3AsyncService.listFilesInFolder(folderPath);
            return keys != null ? keys : Collections.emptyList();
        } catch (Exception e) {
            System.err.println("S3 파일 목록 조회 실패, 외부 정리는 시도되지 않을 수 있음: " + e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 다중 파일 S3 업로드
     */
    private CompletableFuture<List<String>> uploadMediaFilesToS3(List<MultipartFile> files, Long boardId) {
        List<CompletableFuture<String>> uploadTasks = files.stream()
                .map(file -> {
                    String fileName = S3UploadUtil.buildObjectKey("board_contents/" + boardId, file);
                    try {
                        return s3AsyncService.uploadFile(fileName, file.getBytes(), file.getContentType());
                    } catch (IOException e) {
                        return CompletableFuture.<String>failedFuture(e);
                    }
                })
                .toList();

        return CompletableFuture.allOf(uploadTasks.toArray(new CompletableFuture[0]))
                .handle((v, ex) -> {
                    if (ex != null) {
                        throw new RuntimeException("미디어 파일 업로드 중 오류 발생", ex);
                    }
                    return null;
                })
                .thenApply(v -> uploadTasks.stream().map(CompletableFuture::join).toList());
    }

    @Override
    public Optional<List<BoardResponseDto>> getBoardsByBoothId(Long boothId, Long memberId){
        List<Board> boards = boardRepository.findByBoothId(boothId);
        boolean includeHidden = memberId != null && isAdminMember(memberId);
        List<BoardResponseDto> boardDtos = boards.stream()
                .filter(board -> includeHidden || board.isPublic())
                .map(board -> {
                    BoardDocument document = boardMongoRepository.findByMysqlId(board.getId())
                            .orElseThrow(() -> new ApiException(ErrorCode.BOARD_DOCUMENT_NOT_FOUND));
                    return enrichBoardStats(BoardMapper.toResponseDto(board, document));
                })
                .sorted(boardResponsePinnedThenNewest())
                .toList();
        return Optional.of(boardDtos);
    }

    @Override
    public Optional<List<BoardResponseDto>> getBoardsByEventIdAndScope(Long eventId, BoardScope scope, Long memberId) {
        List<Board> boards = boardRepository.findByEventIdAndScope(eventId, scope);
        boolean includeHidden = memberId != null && isAdminMember(memberId);
        Comparator<BoardResponseDto> sort =
                scope == BoardScope.EVENT_FREE
                        ? Comparator.comparing(BoardResponseDto::getId, Comparator.reverseOrder())
                        : boardResponsePinnedThenNewest();
        List<BoardResponseDto> boardDtos = boards.stream()
                .filter(board -> includeHidden || board.isPublic())
                .map(board -> {
                    BoardDocument document = boardMongoRepository.findByMysqlId(board.getId())
                            .orElseThrow(() -> new ApiException(ErrorCode.BOARD_DOCUMENT_NOT_FOUND));
                    return enrichBoardStats(BoardMapper.toResponseDto(board, document));
                })
                .sorted(sort)
                .toList();
        return Optional.of(boardDtos);
    }

    /** 게시글 카드/상세 노출용 통계값 주입 */
    private BoardResponseDto enrichBoardStats(BoardResponseDto dto) {
        if (dto.getId() == null) {
            return dto;
        }
        long cooldownViews = analyticsLogRepository.countDistinctActorsByActionTypeAndTargetKey(
                AnalyticsActionType.BOARD_VIEW, String.valueOf(dto.getId()));
        dto.setCooldownViewCount(cooldownViews);
        dto.setViewCount(cooldownViews);
        if (dto.getLikeCount() == null) {
            dto.setLikeCount(0L);
        }
        if (dto.getCommentsCount() == null) {
            dto.setCommentsCount(0);
        }
        return dto;
    }

    /** 고정 글을 항상 위로, 그다음 최신순(id 내림차순) — 자유게시판에는 사용하지 않음 */
    private static Comparator<BoardResponseDto> boardResponsePinnedThenNewest() {
        return Comparator.comparing(BoardResponseDto::isPinned).reversed()
                .thenComparing(BoardResponseDto::getId, Comparator.reverseOrder());
    }

    private void assertBoardVisibleToMember(Board board, Long memberId) {
        if (board.isPublic()) {
            return;
        }
        if (memberId == null) {
            throw new ApiException(ErrorCode.BOARD_NOT_FOUND);
        }
        if (isAdminMember(memberId)) {
            return;
        }
        if (board.getAuthor() != null && board.getAuthor().getId().equals(memberId)) {
            return;
        }
        throw new ApiException(ErrorCode.BOARD_NOT_FOUND);
    }

    private boolean isAdminMember(Long memberId) {
        if (memberId == null) {
            return false;
        }
        return memberRepository.findById(memberId)
                .map(member -> member.getRole() == Role.ADMIN)
                .orElse(false);
    }
}

