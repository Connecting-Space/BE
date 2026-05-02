package CS.back.domain.event.repository;

import CS.back.domain.event.entity.EventParticipationRequest;
import CS.back.domain.event.entity.ParticipationRequestStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventParticipationRequestRepository extends JpaRepository<EventParticipationRequest, Long> {

    List<EventParticipationRequest> findByEvent_Id(Long eventId);

    Optional<EventParticipationRequest> findByEvent_IdAndMember_Id(Long eventId, Long memberId);

    void deleteByMember_Id(Long memberId);

    @Query(
            "select r from EventParticipationRequest r join fetch r.member m where r.event.id = :eventId"
                    + " and r.status = :status order by r.createdAt asc")
    List<EventParticipationRequest> findByEventIdAndStatus(
            @Param("eventId") Long eventId, @Param("status") ParticipationRequestStatus status);
}
