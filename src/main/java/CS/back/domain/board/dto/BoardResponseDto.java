package CS.back.domain.board.dto;

import CS.back.domain.board.entity.BoardDocument;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BoardResponseDto {
    private Long id;
    private String title;
    private String titleImage;
    private boolean pinned;
    /** 이벤트 공지: 댓글 허용 여부. 자유·부스 게시글은 항상 true로 내려감 */
    private boolean commentsEnabled = true;
    /** false면 비공개 — 관리자·작성자만 상세 조회 가능 */
    private boolean isPublic = true;
    /** 이벤트에 연결된 게시글일 때 댓글 맥락·배지용 (nullable) */
    private Long eventId;
    /** 목록 정렬·표시용 */
    private LocalDateTime createdAt;
    /** 댓글 수(삭제 댓글 자리 포함하지 않는 저장 카운트) */
    private Integer commentsCount = 0;
    /** 게시글 좋아요 수(현재 미지원, 기본 0) */
    private Long likeCount = 0L;
    /** BOARD_VIEW 기준 고유 actor 수(쿨다운 조회수) */
    private Long cooldownViewCount = 0L;
    /** 목록/상세 공통 노출용 조회수(쿨다운 기준) */
    private Long viewCount = 0L;
    private String authorName;
    private String authorProfileImageUrl;
    /** 작성자 회원 id — 클라이언트에서 본인 글 수정·삭제 버튼 표시용 */
    private Long authorMemberId;
    private List<BoardDocument.ContentDto> contents;
}
