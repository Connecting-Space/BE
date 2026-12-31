package CS.back.domain.qr;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Getter
@NoArgsConstructor
@Table(name = "qr_visit", indexes = @Index(columnList = "placement_code,visited_at"))
class QrVisit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "placement_code")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private QrPlacement placement;

    @Column(name = "visited_at", nullable = false)
    private LocalDateTime visitedAt;

    // Scans without a valid returned cookie stay in traffic counts with both fields null.
    @Column(name = "visitor_key", length = 43)
    private String visitorKey;

    @Column(name = "visit_token", length = 36, unique = true)
    private String token;

    QrVisit(QrPlacement placement, LocalDateTime visitedAt, String visitorKey) {
        this.placement = placement;
        this.visitedAt = visitedAt;
        this.visitorKey = visitorKey;
        this.token = visitorKey == null ? null : UUID.randomUUID().toString();
    }
}
