package CS.back.domain.qr;

import CS.back.domain.event.entity.Event;
import jakarta.persistence.*;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Getter
@NoArgsConstructor
@Check(name = "ck_qr_one_destination", constraints = "booth_id is null or booklet_booth_id is null")
@Table(name = "qr_placement", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"event_id", "label"}),
        @UniqueConstraint(name = "uq_qr_event_booth", columnNames = {"event_id", "booth_id"}),
        @UniqueConstraint(name = "uq_qr_event_booklet", columnNames = {"event_id", "booklet_booth_id"})})
class QrPlacement {
    @Id
    @Column(length = 36)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Event event;

    @Column(nullable = false, length = 60)
    private String label;

    // Preserve booth_id exclusively for physical scans, including existing printed cards.
    @Column(name = "booth_id", updatable = false)
    private Long boothId;

    @Column(name = "booklet_booth_id", updatable = false)
    private Long bookletBoothId;

    QrSource source() {
        if (bookletBoothId != null) return QrSource.BOOKLET;
        return boothId == null ? QrSource.LOCATION : QrSource.BOOTH;
    }

    Long destination() {
        return bookletBoothId == null ? boothId : bookletBoothId;
    }

    // Coordinates on the organizer's layout, never a visitor's device position.
    @Column(name = "map_x")
    private Double mapX;

    @Column(name = "map_y")
    private Double mapY;

    void position(Double x, Double y) {
        this.mapX = x;
        this.mapY = y;
    }

    QrPlacement(Event event, String label) {
        this(event, label, null);
    }

    QrPlacement(Event event, String label, Long boothId) {
        this(event, label, boothId, boothId == null ? QrSource.LOCATION : QrSource.BOOTH);
    }

    QrPlacement(Event event, String label, Long destination, QrSource source) {
        if ((source == QrSource.LOCATION) != (destination == null)) {
            throw new IllegalArgumentException("Only location QR codes may omit the booth.");
        }
        this.code = UUID.randomUUID().toString();
        this.event = event;
        this.label = label;
        if (source == QrSource.BOOKLET) this.bookletBoothId = destination;
        else this.boothId = destination;
    }
}
