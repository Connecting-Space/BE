package CS.back.domain.comment.entity;

import CS.back.domain.member.entity.Member;
import CS.back.global.entity.BaseEntity;
import CS.back.global.entity.TargetType;
import jakarta.persistence.*;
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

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
