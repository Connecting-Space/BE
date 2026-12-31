package CS.back.domain.qr;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@NoArgsConstructor
@Table(name = "qr_action", indexes = @Index(columnList = "visit_id,booth_id,action_type"),
        uniqueConstraints = @UniqueConstraint(name = "uq_qr_action_source", columnNames = {"action_type", "source_id"}))
class QrAction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visit_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private QrVisit visit;

    // Preserve historical counts when a booth is removed.
    @Column(name = "booth_id", nullable = false)
    private Long boothId;

    @Column(name = "action_type", nullable = false, length = 32)
    @Enumerated(EnumType.STRING)
    private QrActionType type;

    // Primary key of the saved rating. UI-only actions have no source.
    @Column(name = "source_id")
    private Long sourceId;

    @Column(name = "acted_at", nullable = false)
    private LocalDateTime actedAt;

    QrAction(QrVisit visit, Long boothId, QrActionType type, LocalDateTime actedAt) {
        this(visit, boothId, type, actedAt, null);
    }

    QrAction(QrVisit visit, Long boothId, QrActionType type, LocalDateTime actedAt, Long sourceId) {
        this.sourceId = sourceId;
        this.visit = visit;
        this.boothId = boothId;
        this.type = type;
        this.actedAt = actedAt;
    }
}
