package CS.back.domain.eventLike.repository;

import CS.back.domain.eventLike.entity.EventLike;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventLikeRepository extends JpaRepository<EventLike,Long> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from EventLike el where el.member.id = :memberId")
    void deleteByMemberId(@Param("memberId") Long memberId);

    boolean existsByMemberIdAndEventId(Long memberId, Long eventId);
    int countByEventId(Long eventId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from EventLike el where el.member.id = :memberId and el.event.id = :eventId")
    int deleteByMemberIdAndEventId(@Param("memberId") Long memberId, @Param("eventId") Long eventId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from EventLike el where el.event.id = :eventId")
    void deleteByEvent_Id(@Param("eventId") Long eventId);
    @EntityGraph(attributePaths = {
            "event",
            "event.eventRoles",
            "event.eventRoles.member"
    })
    Page<EventLike> findAllByMemberId(Long memberId, Pageable pageable);
}
