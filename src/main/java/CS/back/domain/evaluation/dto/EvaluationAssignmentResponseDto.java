package CS.back.domain.evaluation.dto;

import CS.back.domain.evaluation.entity.EvaluationTargetType;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EvaluationAssignmentResponseDto {

    private Long assignmentId;
    private Long eventId;
    private Long templateId;
    private Long judgeMemberId;
    private EvaluationTargetType targetType;
    private Long targetId;
    private boolean active;
}
