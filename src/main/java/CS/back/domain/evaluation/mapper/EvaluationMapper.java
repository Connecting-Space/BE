package CS.back.domain.evaluation.mapper;

import CS.back.domain.evaluation.dto.EvaluationResponseDetailDto;
import CS.back.domain.evaluation.dto.EvaluationResponseDto;
import CS.back.domain.evaluation.entity.Evaluation;
import CS.back.domain.evaluation.entity.EvaluationResponse;
import java.util.List;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.experimental.UtilityClass;

@UtilityClass
public class EvaluationMapper {

    public static EvaluationResponseDetailDto toResponseDetailDto(EvaluationResponse response){
        return new EvaluationResponseDetailDto(
                response.getId(),
                response.getEvaluationItem().getId(),
                response.getEvaluationItem().getName(),
                response.getScoreValue(),
                response.getBooleanValue(),
                response.getTextValue()
        );
    }

    public static EvaluationResponseDto toResponseDto(Evaluation evaluation, List<EvaluationResponse> responses){
        return new EvaluationResponseDto(
                evaluation.getId(),
                evaluation.getEvent().getId(),
                evaluation.getEvaluationTemplate().getId(),
                evaluation.getJudgeMember().getId(),
                evaluation.getTargetType(),
                evaluation.getTargetId(),
                evaluation.getEvaluationStatus(),
                evaluation.getTotalScore(),
                evaluation.getOverallComment(),
                responses.stream().map(EvaluationMapper::toResponseDetailDto).toList()
        );
    }
}
