package CS.back.domain.event.service;

import CS.back.domain.board.service.BoardService;
import CS.back.domain.evaluation.entity.Evaluation;
import CS.back.domain.evaluation.entity.EvaluationTemplate;
import CS.back.domain.evaluation.repository.EvaluationAssignmentRepository;
import CS.back.domain.evaluation.repository.EvaluationItemRepository;
import CS.back.domain.evaluation.repository.EvaluationRepository;
import CS.back.domain.evaluation.repository.EvaluationTemplateRepository;
import CS.back.domain.event.repository.BoothSlotInviteTokenRepository;
import CS.back.domain.event.repository.BoothClaimInviteTokenRepository;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.event.repository.EventParticipationRequestRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.eventBookmark.repository.EventBookmarkRepository;
import CS.back.domain.eventLike.repository.EventLikeRepository;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.schedule.repository.EventScheduleRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이벤트 삭제 전 {@code event_id} 외래키를 가진 행들을 안전한 순서로 제거합니다.
 */
@Service
@RequiredArgsConstructor
public class EventCascadeDeleteService {

    private final EvaluationRepository evaluationRepository;
    private final EvaluationAssignmentRepository evaluationAssignmentRepository;
    private final EvaluationTemplateRepository evaluationTemplateRepository;
    private final EvaluationItemRepository evaluationItemRepository;
    private final EventParticipationRequestRepository participationRequestRepository;
    private final EventBoothSlotAssignmentRepository boothSlotAssignmentRepository;
    private final BoothSlotInviteTokenRepository boothSlotInviteTokenRepository;
    private final BoothClaimInviteTokenRepository boothClaimInviteTokenRepository;
    private final EventRoleRepository eventRoleRepository;
    private final EventLikeRepository eventLikeRepository;
    private final EventBookmarkRepository eventBookmarkRepository;
    private final EventScheduleRepository eventScheduleRepository;
    private final MapLayoutRepository mapLayoutRepository;
    private final BoardService boardService;
    private final EventRepository eventRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public void deleteAllDependentRows(Long eventId) {
        List<Evaluation> evaluations = evaluationRepository.findByEvent_Id(eventId);
        evaluationRepository.deleteAll(evaluations);

        evaluationAssignmentRepository.deleteAll(evaluationAssignmentRepository.findByEvent_Id(eventId));

        List<EvaluationTemplate> templates = evaluationTemplateRepository.findByEvent_Id(eventId);
        for (EvaluationTemplate t : templates) {
            evaluationItemRepository.deleteAll(evaluationItemRepository.findByEvaluationTemplate_Id(t.getId()));
        }
        evaluationTemplateRepository.deleteAll(templates);

        participationRequestRepository.deleteAll(participationRequestRepository.findByEvent_Id(eventId));
        boothSlotAssignmentRepository.deleteAll(boothSlotAssignmentRepository.findByEvent_Id(eventId));
        boothSlotInviteTokenRepository.deleteAll(boothSlotInviteTokenRepository.findByEvent_Id(eventId));
        // booth_claim_invite_token.event_id FK가 event 삭제를 막지 않도록 선행 삭제한다.
        boothClaimInviteTokenRepository.deleteByEvent_Id(eventId);

        eventRoleRepository.deleteByEvent_Id(eventId);
        eventBookmarkRepository.deleteByEvent_Id(eventId);
        eventLikeRepository.deleteByEvent_Id(eventId);
        eventScheduleRepository.deleteByEvent_Id(eventId);

        mapLayoutRepository.findByEventId(eventId).ifPresent(mapLayoutRepository::delete);

        boardService.deleteAllBoardsForEvent(eventId);

        eventRepository.deleteEventBoothJoinRowsByEventId(eventId);

        entityManager.flush();
        entityManager.clear();
    }
}
