package CS.back.domain.evaluation.repository;

import CS.back.domain.evaluation.entity.EvaluationItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationItemRepository extends JpaRepository<EvaluationItem, Long> {
    List<EvaluationItem> findByEvaluationTemplate_Id(Long templateId);
    Optional<EvaluationItem> findByIdAndEvaluationTemplate_Id(Long itemId, Long templateId);
}
