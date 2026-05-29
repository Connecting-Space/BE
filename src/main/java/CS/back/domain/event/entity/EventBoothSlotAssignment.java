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
                /** 동일 부스가 한 이벤트의 여러 칸에 중복 연결되지 않도록 (linked_booth_id null 행은 여러 개 허용) */
                @UniqueConstraint(columnNames = {"event_id", "linked_booth_id"})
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
    @Column(name = "slot_id", nullable = false, length = 512)
    private String slotId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_booth_id")
    private Booth linkedBooth;
}
