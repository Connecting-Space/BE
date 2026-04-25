package CS.back.domain.evaluation.dto;

import CS.back.domain.evaluation.entity.EvaluationTargetType;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class EvaluationAssignmentCreateRequestDto {

    @NotNull
    private Long templateId;

    @NotNull
    private Long judgeMemberId;

    @NotNull
    private EvaluationTargetType targetType;

    @NotNull
    private Long targetId;

    private boolean active;

}
