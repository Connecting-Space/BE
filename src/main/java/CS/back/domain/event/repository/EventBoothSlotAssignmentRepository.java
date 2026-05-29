package CS.back.domain.event.repository;

import CS.back.domain.event.entity.EventBoothSlotAssignment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventBoothSlotAssignmentRepository extends JpaRepository<EventBoothSlotAssignment, Long> {

    Optional<EventBoothSlotAssignment> findByEvent_IdAndSlotId(Long eventId, String slotId);

    Optional<EventBoothSlotAssignment> findByEvent_IdAndMember_Id(Long eventId, Long memberId);

    List<EventBoothSlotAssignment> findAllByEvent_IdAndMember_Id(Long eventId, Long memberId);

    List<EventBoothSlotAssignment> findByEvent_Id(Long eventId);

    void deleteByMember_Id(Long memberId);

    Optional<EventBoothSlotAssignment> findByEvent_IdAndLinkedBooth_Id(Long eventId, Long linkedBoothId);

    List<EventBoothSlotAssignment> findByLinkedBooth_Id(Long linkedBoothId);
}
