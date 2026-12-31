package CS.back.domain.booklet;

import CS.back.domain.event.entity.Event;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "event_booklet")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class EventBooklet extends BaseEntity {
    @Id
    @Column(name = "event_id")
    private Long eventId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "event_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Event event;

    @Getter
    @Column(name = "draft_json", nullable = false, columnDefinition = "LONGTEXT")
    private String draftJson;

    EventBooklet(Event event, String draftJson) {
        this.event = event;
        this.draftJson = draftJson;
    }

    void replace(String draftJson) {
        this.draftJson = draftJson;
    }
}
