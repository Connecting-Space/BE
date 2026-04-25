package CS.back.domain.evaluation.dto;

import CS.back.domain.evaluation.entity.EvaluationStatus;
import CS.back.domain.evaluation.entity.EvaluationTargetType;
import java.math.BigDecimal;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EvaluationResponseDto {

    private Long evaluationId;
    private Long eventId;
    private Long templateId;
    private Long judgeMemberId;
    private EvaluationTargetType targetType;
    private Long targetId;
    private EvaluationStatus status;
    private BigDecimal totalScore;
    private String overallComment;
    private List<EvaluationResponseDetailDto> responses;
}
