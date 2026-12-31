package CS.back.domain.boothRating;

import CS.back.domain.booth.entity.Booth;
import CS.back.domain.member.entity.Member;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "booth_rating",
        uniqueConstraints = @UniqueConstraint(name = "uq_booth_rating_member", columnNames = {"booth_id", "member_id"}),
        indexes = @Index(name = "idx_booth_rating_created", columnList = "booth_id,created_at,id"))
@Check(name = "chk_booth_rating_score", constraints = "score between 1 and 5")
public class BoothRating extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booth_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Booth booth;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Member member;

    // As with booth likes, eventId records the context of the original submission.
    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(nullable = false)
    private int score;

    @Column(name = "review_text", length = 1000)
    private String comment;

    BoothRating(Booth booth, Member member, RatingRequest input) {
        this.booth = booth;
        this.member = member;
        this.eventId = input.eventId();
        this.score = input.score();
        this.comment = input.comment() == null || input.comment().isBlank() ? null : input.comment().strip();
    }
}
