package CS.back.domain.event.entity;

import CS.back.domain.member.entity.Member;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
public class EventRole extends BaseEntity {

    @EmbeddedId
    private EventRoleId id;

    @MapsId("memberId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    @MapsId("eventId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private Event event;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private EventRoleType role;

    public EventRole(EventRoleId id, Member member, Event event, EventRoleType role) {
        this.id = id;
        this.member = member;
        this.event = event;
        this.role = role;
    }

    // 편의 생성자: id를 직접 설정하지 않고 member/event를 통해 @MapsId가 id를 채우도록 사용
    public EventRole(Member member, Event event, EventRoleType role) {
        this.id = new EventRoleId();
        this.member = member;
        this.event = event;
        this.role = role;
    }

    public static EventRole of(Member member, Event event, EventRoleType role) {
        // id를 직접 생성하지 않습니다. JPA가 @MapsId로 member/event의 id를 사용해 id를 채우게 합니다.
        EventRole er = new EventRole(member, event, role);
        return er;
    }
}
