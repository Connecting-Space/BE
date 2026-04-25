package CS.back.domain.evaluation.dto;

import CS.back.domain.evaluation.entity.EvaluationStatus;
import CS.back.domain.evaluation.entity.EvaluationTargetType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class EvaluationSubmitRequestDto {

    @NotNull
    private Long templateId;

    @NotNull
    private EvaluationTargetType targetType;

    @NotNull
    private Long targetId;

    @NotNull
    private EvaluationStatus status;

    private String overallComment;

    @Valid
    @NotEmpty
    private List<EvaluationResponseRequestDto> responses;
}
