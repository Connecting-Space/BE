package CS.back.domain.event.repository;

import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleId;
import CS.back.domain.event.entity.EventRoleType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface EventRoleRepository extends JpaRepository<EventRole, EventRoleId> {

    @Query(
            """
            select er from EventRole er
            join fetch er.member
            where er.event.id = :eventId
            """)
    List<EventRole> findByEventIdWithMember(@Param("eventId") Long eventId);

    @Query(
            """
            select er from EventRole er
            join fetch er.member
            where er.event.id in :eventIds
              and er.role = :role
            """)
    List<EventRole> findByEventIdInAndRoleWithMember(
            @Param("eventIds") Collection<Long> eventIds, @Param("role") EventRoleType role);

    @Modifying
    @Transactional
    @Query(value = "INSERT INTO event_role (member_id, event_id, role, created_at, updated_at) VALUES (:memberId, :eventId, :role, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", nativeQuery = true)
    int insertNative(@Param("memberId") Long memberId, @Param("eventId") Long eventId, @Param("role") String role);

    @Query("""
        select er
        from EventRole er
        where er.event.id = :eventId
          and er.member.id in :memberIds
    """)
    List<EventRole> findByEventIdAndMemberIds(@Param("eventId") Long eventId,
                                              @Param("memberIds") Collection<Long> memberIds);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from EventRole er where er.member.id = :memberId")
    void deleteByMemberId(@Param("memberId") Long memberId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from EventRole er where er.event.id = :eventId")
    void deleteByEvent_Id(@Param("eventId") Long eventId);

    @Query("""
        select case when count(er) > 0 then true else false end
        from EventRole er
        where er.event.id = :eventId
          and er.member.id = :memberId
          and er.role = :role
        """)
    boolean existsByEventIdAndMemberIdAndRole(
            @Param("eventId") Long eventId,
            @Param("memberId") Long memberId,
            @Param("role") EventRoleType role);
}