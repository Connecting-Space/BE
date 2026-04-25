package CS.back.domain.evaluation.service;

import CS.back.domain.evaluation.dto.EvaluationResponseDto;
import CS.back.domain.evaluation.dto.EvaluationSubmitRequestDto;
import CS.back.domain.evaluation.dto.EvaluationSummaryResponseDto;
import CS.back.domain.evaluation.entity.EvaluationTargetType;
import java.util.List;

public interface EvaluationService {
    EvaluationResponseDto submitEvaluation(Long memberId, Long eventId, EvaluationSubmitRequestDto requestDto);
    EvaluationResponseDto updateEvaluation(Long memberId, Long eventId, Long evaluationId, EvaluationSubmitRequestDto requestDto);
    List<EvaluationResponseDto> getEvaluationsByEvent(Long eventId);
    List<EvaluationResponseDto> getMyEvaluations(Long memberId, Long eventId);
    EvaluationSummaryResponseDto summarizeEvaluationsByTarget(Long eventId, EvaluationTargetType targetType, Long targetId);
}
