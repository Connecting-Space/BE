package CS.back.domain.evaluation.service;

import CS.back.domain.evaluation.dto.EvaluationTemplateCreateRequestDto;
import CS.back.domain.evaluation.dto.EvaluationTemplateResponseDto;
import java.util.List;

public interface EvaluationTemplateService {
    EvaluationTemplateResponseDto createTemplate(Long memberId, Long eventId, EvaluationTemplateCreateRequestDto requestDto);
    List<EvaluationTemplateResponseDto> getTemplates(Long eventId);
}
