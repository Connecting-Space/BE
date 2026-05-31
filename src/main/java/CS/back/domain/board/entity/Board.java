package CS.back.domain.board.entity;

import CS.back.domain.booth.entity.Booth;
import CS.back.domain.event.entity.Event;
import CS.back.domain.member.entity.Member;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Board extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String mongoId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booth_id")
    private Booth booth;

    @Enumerated(EnumType.STRING)
    private BoardScope scope;

    @Column(name = "commentsCount")
    private Integer commentsCount = 0;

    @Column(name = "likesCount")
    private Integer likesCount = 0;

    private boolean pinned = false;

    /** 이벤트 공지(EVENT_NOTICE)만 의미 있음 — false면 댓글 비허용. 그 외 스코프는 true 유지 */
    @Column(name = "comments_enabled", nullable = false)
    private boolean commentsEnabled = true;

    /** false면 목록·비관리자 상세에서 숨김 — 관리자만 비공개 전환 가능 */
    @Column(name = "is_public", nullable = false)
    private boolean isPublic = true;

    public void increaseCommentsCount() {
        if (this.commentsCount == null) this.commentsCount = 0;
        this.commentsCount++;
    }

    public void decreaseCommentsCount() {
        if (this.commentsCount != null && this.commentsCount > 0) {
            this.commentsCount--;
        }
    }

    public void increaseLikesCount() {
        if (this.likesCount == null) this.likesCount = 0;
        this.likesCount++;
    }

    public void decreaseLikesCount() {
        if (this.likesCount != null && this.likesCount > 0) {
            this.likesCount--;
        }
    }
}
