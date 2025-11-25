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

    public static EventRole of(Member member, Event event, EventRoleType role) {
        EventRoleId id = new EventRoleId(member.getId(), event.getId());
        EventRole er = new EventRole(id, member, event, role);
        // 양방향 연관관계 설정
        if (member.getEventRoles() != null) member.getEventRoles().add(er);
        if (event.getEventRoles() != null) event.getEventRoles().add(er);
        return er;
    }
}
