package CS.back.domain.event.repository;

import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.member.entity.Member;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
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

    @org.springframework.data.jpa.repository.Query("SELECT DISTINCT e FROM Event e LEFT JOIN FETCH e.eventRoles er LEFT JOIN FETCH er.member")
    List<Event> findAllWithRoles();
}
