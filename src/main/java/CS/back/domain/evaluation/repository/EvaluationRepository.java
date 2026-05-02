package CS.back.domain.evaluation.repository;

import CS.back.domain.evaluation.entity.Evaluation;
import CS.back.domain.evaluation.entity.EvaluationItem;
import CS.back.domain.evaluation.entity.EvaluationTargetType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {
    List<Evaluation> findByEvent_Id(Long eventId);
    List<Evaluation> findByEvent_IdAndJudgeMember_Id(Long eventId, Long judgeMemberId);
    List<Evaluation> findByEvent_IdAndTargetTypeAndTargetId(Long eventId, EvaluationTargetType targetType, Long targetId);
    List<Evaluation> findByTargetTypeAndTargetId(EvaluationTargetType targetType, Long targetId);
    Optional<Evaluation> findByIdAndEvent_Id(Long id, Long eventId);

    void deleteByJudgeMember_Id(Long judgeMemberId);
}
