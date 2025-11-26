package CS.back.domain.comment.entity;

import CS.back.global.entity.TargetType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "anonymous_comment")
@Getter
@Setter
@NoArgsConstructor
public class AnonymousComment {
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

    @Column(name = "visitor_id", nullable = false, length = 255)
    private String visitorId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public AnonymousComment(TargetType targetType, Long targetId, String content, String visitorId) {
        this.targetType = targetType;
        this.targetId = targetId;
        this.content = content;
        this.visitorId = visitorId;
        this.createdAt = Instant.now();
    }
}

