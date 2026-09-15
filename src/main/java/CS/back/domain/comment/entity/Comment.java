package CS.back.domain.comment.entity;

import CS.back.domain.member.entity.Member;
import CS.back.global.entity.BaseEntity;
import CS.back.global.entity.TargetType;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "comment")
@Getter
@Setter
@NoArgsConstructor
public class Comment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "is_anonymous", nullable = false)
    private Boolean isAnonymous = false;

    // 스레드(루트) 식별자: 루트 댓글이면 rootId = 본인 id
    @Column(name = "root_id")
    private Long rootId;

    // 깊이: 루트=0, 대댓글=1 (나중에 2,3... 확장 가능)
    @Column(name = "depth", nullable = false)
    private int depth = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false)
    private TargetType targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "content", nullable = false, length = 2000)
    private String content;

    /** 부스 댓글만: 작성 시점의 이벤트 맥락(분석·대시보드용). 이벤트/게시판 댓글은 null */
    @Column(name = "event_id")
    private Long eventId;

    @Column(name = "edited_at")
    private LocalDateTime editedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "author_name", length = 200)
    private String authorName;

    @Column(name = "author_profile_image_url", length = 2048)
    private String authorProfileImageUrl;

    /** 기존 일괄 백필·관리자 수동 생성 댓글은 부스 운영자 배지를 표시하지 않음 */
    @Column(name = "admin_created", nullable = false)
    private boolean adminCreated = false;

    // parent comment (nullable)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Comment parent;

    public Comment(Boolean isAnonymous, TargetType targetType, Long targetId, String content, Member member) {
        this.isAnonymous = (isAnonymous != null) ? isAnonymous : false;
        this.targetType = targetType;
        this.targetId = targetId;
        this.content = content;
        this.member = member;
    }

    // BaseTimeEntity의 deletedAt 사용
    public void softDelete() {
        this.markAsDeleted();
    }
}
