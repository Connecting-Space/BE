package CS.back.domain.schedule.repository;

import CS.back.domain.schedule.entity.EventSchedule;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventScheduleRepository extends JpaRepository<EventSchedule, Long> {

    Optional<EventSchedule> findByIdAndEvent_Id(Long scheduleId, Long eventId);
    List<EventSchedule> findByEvent_IdOrderByStartTimeAscDisplayOrderAsc(Long eventId);
    List<EventSchedule> findAllByEvent_IdAndIdIn(Long eventId, List<Long> scheduleIds);
    List<EventSchedule> findByEvent_IdAndStartTimeOrderByDisplayOrderAsc(Long eventId, LocalDateTime startTime);
    @Query("""
        select coalesce(max(es.displayOrder), 0)
        from EventSchedule es
        where es.event.id = :eventId
          and es.startTime = :startTime
    """)
    Integer findMaxDisplayOrderByEventIdAndStartTime(
            @Param("eventId") Long eventId,
            @Param("startTime") LocalDateTime startTime
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from EventSchedule es where es.event.id = :eventId")
    void deleteByEvent_Id(@Param("eventId") Long eventId);
}
