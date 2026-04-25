package CS.back.domain.event.entity;

import CS.back.domain.booth.entity.Booth;
import CS.back.domain.member.entity.Member;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "event_booth_slot_assignment",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"event_id", "slot_id"}),
                @UniqueConstraint(columnNames = {"event_id", "member_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
public class EventBoothSlotAssignment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    /** 배치도(React Flow) 노드 id — 예: slot-173… */
    @Column(name = "slot_id", nullable = false, length = 128)
    private String slotId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_booth_id")
    private Booth linkedBooth;
}
