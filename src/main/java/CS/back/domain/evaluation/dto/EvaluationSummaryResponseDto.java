package CS.back.domain.evaluation.dto;


import CS.back.domain.evaluation.entity.EvaluationTargetType;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EvaluationSummaryResponseDto {

    private Long eventId;
    private EvaluationTargetType targetType;
    private Long targetId;
    private int submittedCount;
    private BigDecimal totalScoreSum;
    private BigDecimal averageScore;
    private BigDecimal highestScore;
    private BigDecimal lowestScore;
}
