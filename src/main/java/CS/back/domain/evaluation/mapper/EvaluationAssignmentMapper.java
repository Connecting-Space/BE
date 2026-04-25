package CS.back.domain.evaluation.mapper;

import CS.back.domain.evaluation.dto.EvaluationAssignmentResponseDto;
import CS.back.domain.evaluation.entity.EvaluationAssignment;
import lombok.NoArgsConstructor;
import lombok.experimental.UtilityClass;

@UtilityClass
public class EvaluationAssignmentMapper {

    public static EvaluationAssignmentResponseDto toResponseDto(EvaluationAssignment assignment){
        return new EvaluationAssignmentResponseDto(
                assignment.getId(),
                assignment.getEvaluationTemplate().getId(),
                assignment.getEvent().getId(),
                assignment.getJudgeMember().getId(),
                assignment.getTargetType(),
                assignment.getTargetId(),
                assignment.isActive()
        );
    }

}
