package CS.back.domain.boothLike.repository;

import CS.back.domain.boothLike.entity.BoothLike;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoothLikeRepository extends JpaRepository<BoothLike, Long> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from BoothLike bl where bl.member.id = :memberId")
    void deleteByMemberId(@Param("memberId") Long memberId);

    boolean existsByMemberIdAndBoothId(Long memberId, Long boothId);

    Optional<BoothLike> findByMemberIdAndBoothId(Long memberId, Long boothId);

    @EntityGraph(attributePaths = {"booth", "booth.owner", "booth.events"})
    Page<BoothLike> findAllByMemberIdOrderByCreatedAtDesc(Long memberId, Pageable pageable);

    long countByBoothId(Long boothId);

    @Query("select bl.createdAt from BoothLike bl where bl.booth.id = :boothId")
    List<LocalDateTime> findCreatedAtByBoothId(@Param("boothId") Long boothId);

    void deleteByMemberIdAndBoothId(Long memberId, Long boothId);

    @Query("""
            select bl.eventId as eventId, count(bl) as cnt
            from BoothLike bl
            where bl.booth.id = :boothId
            group by bl.eventId
            """)
    List<EventLikeCountProjection> countByBoothIdGroupByEventId(@Param("boothId") Long boothId);

    @Query("""
            select distinct bl.eventId
            from BoothLike bl
            where bl.booth.id = :boothId
              and bl.eventId is not null
            """)
    List<Long> findDistinctEventIdsForBoothLikes(@Param("boothId") Long boothId);

    interface EventLikeCountProjection {
        Long getEventId();

        Long getCnt();
    }

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from BoothLike bl where bl.booth.id = :boothId")
    void deleteByBooth_Id(@Param("boothId") Long boothId);
}
