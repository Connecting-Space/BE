package CS.back.domain.comment.entity;

import CS.back.global.entity.TargetType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "anonymous_comment")
@Getter
@Setter
@NoArgsConstructor
public class Comment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false)
    private TargetType targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "content", nullable = false, length = 2000)
    private String content;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "visitor_id", nullable = true, length = 255)
    private String visitorId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    // parent comment (nullable) - 대댓글일 경우 parent를 가리킴
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Comment parent;

    // 자식 댓글(대댓글)
    @OneToMany(mappedBy = "parent", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<Comment> replies = new ArrayList<>();

    public Comment(TargetType targetType, Long targetId, String content, Long memberId) {
        this.targetType = targetType;
        this.targetId = targetId;
        this.content = content;
        this.memberId = memberId;
        this.createdAt = Instant.now();
    }

    // helper
    public void addReply(Comment reply) {
        replies.add(reply);
        reply.setParent(this);
    }
}
