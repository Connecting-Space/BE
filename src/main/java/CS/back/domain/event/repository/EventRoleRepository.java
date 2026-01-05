package CS.back.domain.event.repository;

import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface EventRoleRepository extends JpaRepository<EventRole, EventRoleId> {

    @Modifying
    @Transactional
    @Query(value = "INSERT INTO event_role (member_id, event_id, role, created_at, updated_at) VALUES (:memberId, :eventId, :role, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", nativeQuery = true)
    int insertNative(@Param("memberId") Long memberId, @Param("eventId") Long eventId, @Param("role") String role);
}