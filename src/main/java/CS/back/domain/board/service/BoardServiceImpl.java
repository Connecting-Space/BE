package CS.back.domain.board.service;

import CS.back.domain.board.dto.BoardResponseDto;
import CS.back.domain.board.dto.CreateRequestDto;
import CS.back.domain.board.dto.UpdateRequestDto;
import CS.back.domain.board.entity.Board;
import CS.back.domain.board.entity.BoardDocument;
import CS.back.domain.board.mapper.BoardMapper;
import CS.back.domain.board.repository.BoardMongoRepository;
import CS.back.domain.board.repository.BoardRepository;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.S3.service.S3AsyncService;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityNotFoundException;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BoardServiceImpl implements BoardService {

    private final MemberRepository memberRepository;
    private final BoardRepository boardRepository;
    private final EventRepository eventRepository;
    private final BoothRepository boothRepository;
    private final BoardMongoRepository boardMongoRepository;
    private final ObjectMapper objectMapper;
    private final S3AsyncService s3AsyncService;

    /**
     * 게시물 생성
     */
    @Override
    @Transactional
    public CompletableFuture<BoardResponseDto> createBoard(
            String boardJson, MultipartFile titleImageFile,
            List<MultipartFile> mediaFiles, Long memberId) {

        try {
            CreateRequestDto requestDto = objectMapper.readValue(boardJson, CreateRequestDto.class);
            Member member = memberRepository.findById(memberId)
                    .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

            // 1. MongoDB에 임시 생성
            BoardDocument boardDocument = createTempDocument(requestDto);

            // 2. MySQL Board 생성 및 부모와 연관 설정
            Board board = createAndAssociateBoard(boardDocument, member, requestDto);

            // 3. S3 업로드 (비동기)
            CompletableFuture<List<String>> uploadFuture =
                    (mediaFiles != null && !mediaFiles.isEmpty())
                            ? uploadMediaFilesToS3(mediaFiles, board.getId())
                            : CompletableFuture.completedFuture(Collections.emptyList());

            CompletableFuture<String> titleImageFuture =
                    (titleImageFile != null && !titleImageFile.isEmpty())
                            ? s3AsyncService.uploadFile(
                            "board_images/" + board.getId() + "/" + UUID.randomUUID() + "_" + titleImageFile.getOriginalFilename(),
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

                        // 최종 MongoDB 문서 업데이트 (업로드 완료 후 1회만 저장)
                        boardDocument.setMysqlId(board.getId());
                        boardDocument.setTitleImage(titleImageUrl);
                        boardMongoRepository.save(boardDocument);

                        return BoardMapper.toResponseDto(board, boardDocument);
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

        try {
            UpdateRequestDto requestDto = objectMapper.readValue(boardJson, UpdateRequestDto.class);

            Board board = boardRepository.findById(boardId)
                    .orElseThrow(() -> new ApiException(ErrorCode.BOARD_NOT_FOUND));
            BoardDocument boardDocument = boardMongoRepository.findByMysqlId(boardId)
                    .orElseThrow(() -> new ApiException(ErrorCode.BOARD_DOCUMENT_NOT_FOUND));

            // 1. 기본 데이터 수정
            board.setTag(requestDto.getTag());
            boardRepository.save(board);

            boardDocument.setTitle(requestDto.getTitle());
            boardDocument.setContents(requestDto.getContents());

            // 2. 미디어 파일 교체 (여러 장)
            CompletableFuture<List<String>> mediaUploadFuture =
                    (newMediaFiles != null && !newMediaFiles.isEmpty())
                            ? uploadMediaFilesToS3(newMediaFiles, board.getId())
                            : CompletableFuture.completedFuture(List.of());

            // 3. 타이틀 이미지 교체
            CompletableFuture<String> titleImageFuture =
                    (newTitleImage != null && !newTitleImage.isEmpty())
                            ? s3AsyncService.uploadFile(
                            "board_images/" + boardId + "/" + UUID.randomUUID() + "_" + newTitleImage.getOriginalFilename(),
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

                        return BoardMapper.toResponseDto(board, boardDocument);
                    });

        } catch (IOException e) {
            throw new RuntimeException("게시물 수정 중 오류 발생: " + e.getMessage(), e);
        }
    }

    private BoardDocument createTempDocument(CreateRequestDto dto) {
        BoardDocument doc = new BoardDocument();
        doc.setTitle(dto.getTitle());
        doc.setDescription(dto.getDescription());
        doc.setContents(dto.getContents());
        boardMongoRepository.save(doc);
        return doc;
    }

    private Board createAndAssociateBoard(BoardDocument doc, Member member, CreateRequestDto dto) {
        Board board = new Board();
        board.setMongoId(doc.getId());
        board.setAuthor(member);
        board.setTag(dto.getTag());
        boardRepository.save(board); // 먼저 저장해서 ID 확보

        // 부모와 연관: booth 우선, 없으면 event 사용
        if (dto.getBoothId() != null) {
            Booth booth = boothRepository.findById(dto.getBoothId())
                    .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));
            booth.addBoard(board); // 양방향 동기화 (booth.set 및 board.setBooth 내부 처리)
            // 필요한 경우 boothRepository.save(booth) — 영속성 컨텍스트에 있으면 불필요
        } else if (dto.getEventId() != null) {
            Event event = eventRepository.findById(dto.getEventId())
                    .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
            event.addBoard(board); // 양방향 동기화
        }
        return boardRepository.save(board);
    }


    /**
     * 게시물 상세 조회
     */
    @Override
    @Transactional(readOnly = true)
    public BoardResponseDto getBoard(Long boardId) {
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOARD_NOT_FOUND));
        BoardDocument document = boardMongoRepository.findByMysqlId(boardId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOARD_DOCUMENT_NOT_FOUND));

        return BoardMapper.toResponseDto(board, document);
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

        // TODO: 권한 체크

        // S3 키를 안전하게 조회해서 final로 할당
        final List<String> fileKeys = safeListFilesInFolder(boardId);

        // 부모에서 관계 제거: 보드는 하나의 부모만 가진다고 가정
        Booth booth = board.getBooth();
        if (booth != null) {
            booth.removeBoard(board);
        } else {
            Event event = board.getEvent();
            if (event != null) {
                event.removeBoard(board);
            }
        }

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

    private List<String> safeListFilesInFolder(Long boardId) {
        try {
            String folderPath = "board_images/" + boardId + "/";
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
                    String fileName = "board_contents/" + boardId + "/" + UUID.randomUUID() + "_" + file.getOriginalFilename();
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
    public Optional<List<BoardResponseDto>> getBoardsByBoothId(Long boothId){
        List<Board> boards = boardRepository.findByBoothId(boothId);
        List<BoardResponseDto> boardDtos = boards.stream()
                .map(board -> {
                    BoardDocument document = boardMongoRepository.findByMysqlId(board.getId())
                            .orElseThrow(() -> new ApiException(ErrorCode.BOARD_DOCUMENT_NOT_FOUND));
                    return BoardMapper.toResponseDto(board, document);
                })
                .toList();
        return Optional.of(boardDtos);
    }

    @Override
    public Optional<List<BoardResponseDto>> getBoardsByEventId(Long eventId) {
        List<Board> boards = boardRepository.findByEventId(eventId);
        List<BoardResponseDto> boardDtos = boards.stream()
                .map(board -> {
                    BoardDocument document = boardMongoRepository.findByMysqlId(board.getId())
                            .orElseThrow(() -> new ApiException(ErrorCode.BOARD_DOCUMENT_NOT_FOUND));
                    return BoardMapper.toResponseDto(board, document);
                })
                .toList();
        return Optional.of(boardDtos);
    }
}

