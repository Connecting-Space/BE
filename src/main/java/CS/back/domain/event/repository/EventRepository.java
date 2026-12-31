package CS.back.domain.event.repository;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.member.entity.Member;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface EventRepository extends JpaRepository<Event, Long> {

    @Query("""
        SELECT DISTINCT e FROM Event e
        LEFT JOIN FETCH e.eventRoles er
        LEFT JOIN FETCH er.member
        WHERE e.id = :eventId
    """)
    Optional<Event> findByIdWithRoles(Long eventId);

    @Query("""
        SELECT DISTINCT e
        FROM Event e
        LEFT JOIN FETCH e.eventRoles er
        LEFT JOIN FETCH er.member
        WHERE e.isPublic = true
    """)
    List<Event> findAllWithRoles();

    @Query("""
        SELECT DISTINCT e
        FROM Event e
        LEFT JOIN FETCH e.eventRoles er
        LEFT JOIN FETCH er.member
        WHERE e.isPublic = false
        ORDER BY e.createdAt DESC
    """)
    List<Event> findAllInactiveWithRoles();

     @Query("""
         select distinct e
         from Event e
         join fetch e.eventRoles r
         join fetch r.member m
         where m.id = :memberId
           and r.role in :roles
           and e.isPublic = true
     """)
     List<Event> findAllWithRolesByMemberIdAndRoleIn(@Param("memberId") Long memberId, @Param("roles") List<String> roles);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Event e
        set e.commentsCount = coalesce(e.commentsCount, 0) + :delta
        where e.id = :id
    """)
    int updateCommentsCount(@Param("id") Long id, @Param("delta") int delta);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Event e set e.viewCount = coalesce(e.viewCount, 0) + 1 where e.id = :eventId")
    int incrementViewCount(@Param("eventId") Long eventId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
    update Event e
    set e.viewCount = coalesce(e.viewCount, 0) + :delta
    where e.id = :eventId
""")
    int increaseViewCount(
            @Param("eventId") Long eventId,
            @Param("delta") int delta
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "DELETE FROM event_booth WHERE event_id = :eventId", nativeQuery = true)
    void deleteEventBoothJoinRowsByEventId(@Param("eventId") Long eventId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Event e
        set e.cooldownViewCount = coalesce(e.cooldownViewCount, 0) + 1
        where e.id = :eventId
          and e.cooldownViewCountBackfilled = true
    """)
    int incrementCooldownViewCount(@Param("eventId") Long eventId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
    update Event e
    set e.cooldownViewCount = coalesce(e.cooldownViewCount, 0) + :delta
    where e.id = :eventId
      and e.cooldownViewCountBackfilled = true
""")
    int increaseCooldownViewCount(
            @Param("eventId") Long eventId,
            @Param("delta") int delta
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Event e
        set e.cooldownViewCount = :count,
            e.cooldownViewCountBackfilled = true
        where e.id = :eventId
    """)
    int setCooldownViewCountBackfilled(@Param("eventId") Long eventId, @Param("count") Long count);

    @Query("select e.id from Event e order by e.id asc")
    List<Long> findAllEventIds();

    @Query("""
        select e.id
        from Event e
        where e.cooldownViewCountBackfilled = false
          and exists (
              select 1
              from AnalyticsLog l
              where l.eventId = e.id
                and l.actionType in :actionTypes
          )
        order by e.id asc
        """)
    List<Long> findEventIdsNeedingCooldownViewSync(
            @Param("actionTypes") java.util.Collection<AnalyticsActionType> actionTypes,
            Pageable pageable);
}
