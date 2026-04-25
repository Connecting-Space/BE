package CS.back.domain.evaluation.repository;

import CS.back.domain.evaluation.entity.EvaluationResponse;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationResponseRepository extends JpaRepository<EvaluationResponse, Long> {
    List<EvaluationResponse> findByEvaluation_Id(Long templateId);

    void deleteByEvaluation_Id(Long evaluationId);
}
