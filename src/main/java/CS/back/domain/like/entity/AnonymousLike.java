package CS.back.domain.like.entity;
import CS.back.global.entity.TargetType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "anonymous_like", uniqueConstraints = {@UniqueConstraint(columnNames = {"target_type", "target_id", "visitor_id"})})
@Getter
@Setter
@NoArgsConstructor
public class AnonymousLike {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false)
    private TargetType targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "visitor_id", nullable = false, length = 255)
    private String visitorId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public AnonymousLike(TargetType targetType, Long targetId, String visitorId) {
        this.targetType = targetType;
        this.targetId = targetId;
        this.visitorId = visitorId;
        this.createdAt = Instant.now();
    }
}

