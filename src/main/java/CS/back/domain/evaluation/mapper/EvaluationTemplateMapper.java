package CS.back.domain.evaluation.mapper;

import CS.back.domain.evaluation.dto.EvaluationTemplateResponseDto;
import CS.back.domain.evaluation.entity.EvaluationTemplate;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.experimental.UtilityClass;

@UtilityClass
public class EvaluationTemplateMapper {

    public static EvaluationTemplateResponseDto toResponseDto(EvaluationTemplate template) {
        return new EvaluationTemplateResponseDto(
                template.getId(),
                template.getEvent().getId(),
                template.getName(),
                template.getDescription(),
                template.isActive()
        );
    }

}
