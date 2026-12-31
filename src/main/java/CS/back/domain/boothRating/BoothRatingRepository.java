package CS.back.domain.boothRating;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BoothRatingRepository extends JpaRepository<BoothRating, Long> {
    boolean existsByBoothIdAndMemberId(Long boothId, Long memberId);

    @EntityGraph(attributePaths = "member")
    @Query("""
            select r from BoothRating r join Event e on e.id = r.eventId
            where r.booth.id = :boothId and r.deletedAt is null and r.member.deletedAt is null
              and e.isPublic = true and e.deletedAt is null
            order by r.createdAt desc, r.id desc
            """)
    List<BoothRating> findVisibleByBoothId(Long boothId);
}
