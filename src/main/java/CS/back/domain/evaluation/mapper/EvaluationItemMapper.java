package CS.back.domain.evaluation.mapper;

import CS.back.domain.evaluation.dto.EvaluationItemResponseDto;
import CS.back.domain.evaluation.entity.EvaluationItem;
import lombok.NoArgsConstructor;
import lombok.experimental.UtilityClass;

@UtilityClass
public class EvaluationItemMapper {

    public static EvaluationItemResponseDto toResponseDto(EvaluationItem item) {
        return new EvaluationItemResponseDto(
                item.getId(),
                item.getEvaluationTemplate().getId(),
                item.getName(),
                item.getDescription(),
                item.getType(),
                item.isRequired(),
                item.getMinScore(),
                item.getMaxScore(),
                item.isAllowDecimal(),
                item.getDecimalPlaces(),
                item.getBooleanTrueLabel(),
                item.getBooleanFalseLabel(),
                item.getWeight(),
                item.isActive()
        );
    }
}
