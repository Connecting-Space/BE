package CS.back.domain.evaluation.repository;

import CS.back.domain.evaluation.entity.EvaluationAssignment;
import CS.back.domain.evaluation.entity.EvaluationTargetType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationAssignmentRepository extends JpaRepository<EvaluationAssignment, Long> {
    List<EvaluationAssignment> findByEvent_Id(Long eventId);
    List<EvaluationAssignment> findByEvent_IdAndActiveTrue(Long eventId);
    List<EvaluationAssignment> findByJudgeMember_IdAndEvent_Id(Long JudgeMemberId, Long eventId);
    boolean existsByEvent_IdAndEvaluationTemplate_IdAndJudgeMember_IdAndTargetTypeAndTargetIdAndActiveTrue(
            Long eventId, Long templateId, Long JudgeMemberId, EvaluationTargetType targetType, Long targetId);
    Optional<EvaluationAssignment> findByIdAndEvent_Id(Long id, Long eventId);

    List<EvaluationAssignment> findByTargetTypeAndTargetId(EvaluationTargetType targetType, Long targetId);

    void deleteByJudgeMember_Id(Long judgeMemberId);
}
