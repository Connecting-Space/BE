package CS.back.domain.evaluation.repository;

import CS.back.domain.evaluation.entity.EvaluationTemplate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationTemplateRepository extends JpaRepository<EvaluationTemplate, Long> {

    List<EvaluationTemplate> findByEvent_Id(Long eventId);
    Optional<EvaluationTemplate> findByIdAndEvent_Id(Long templateId, Long eventId);

}
