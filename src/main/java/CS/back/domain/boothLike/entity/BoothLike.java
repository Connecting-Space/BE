package CS.back.domain.boothLike.entity;

import CS.back.domain.booth.entity.Booth;
import CS.back.domain.member.entity.Member;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@NoArgsConstructor
@Getter
@Table(
        name = "booth_like",
        uniqueConstraints = @UniqueConstraint(columnNames = {"booth_id", "member_id"}),
        indexes = {
            @Index(name = "idx_booth_like_booth", columnList = "booth_id"),
            @Index(name = "idx_booth_like_booth_event", columnList = "booth_id, event_id")
        })
public class BoothLike extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booth_id", nullable = false)
    private Booth booth;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    /** 좋아요 시점의 이벤트 맥락(대시보드·분석). 부스 단위 좋아요 1건당 1값 */
    @Setter
    @Column(name = "event_id")
    private Long eventId;

    public BoothLike(Booth booth, Member member) {
        this(booth, member, null);
    }

    public BoothLike(Booth booth, Member member, Long eventId) {
        this.booth = booth;
        this.member = member;
        this.eventId = eventId;
    }
}
