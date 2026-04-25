package CS.back.domain.evaluation.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EvaluationTemplateResponseDto {
    private Long templateId;
    private Long eventId;
    private String name;
    private String description;
    private boolean active;
}
