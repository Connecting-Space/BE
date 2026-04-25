package CS.back.domain.evaluation.controller;

import CS.back.domain.evaluation.dto.EvaluationResponseDto;
import CS.back.domain.evaluation.dto.EvaluationSubmitRequestDto;
import CS.back.domain.evaluation.dto.EvaluationSummaryResponseDto;
import CS.back.domain.evaluation.entity.EvaluationTargetType;
import CS.back.domain.evaluation.service.EvaluationService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/events/{eventId}/evaluations")
public class EvaluationController {

    private final EvaluationService evaluationService;

    @PostMapping
    public ResponseEntity<ApiResponse<EvaluationResponseDto>> submitEvaluation(
            @AuthenticationPrincipal Long memberId, @PathVariable Long eventId, @RequestBody @Valid EvaluationSubmitRequestDto requestDto) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationService.submitEvaluation(memberId, eventId, requestDto));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<EvaluationResponseDto>>> getEvaluationsByEvent(
            @PathVariable Long eventId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationService.getEvaluationsByEvent(eventId));
    }

    @PutMapping("/{evaluationId}")
    public ResponseEntity<ApiResponse<EvaluationResponseDto>> updateEvaluation(
            @AuthenticationPrincipal Long memberId, @PathVariable Long eventId, @PathVariable Long evaluationId, @RequestBody @Valid EvaluationSubmitRequestDto requestDto) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationService.updateEvaluation(memberId, eventId, evaluationId, requestDto));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<List<EvaluationResponseDto>>> getMyEvaluations(
            @AuthenticationPrincipal Long memberId, @PathVariable Long eventId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationService.getMyEvaluations(memberId, eventId));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<EvaluationSummaryResponseDto>> summarizeEvaluations(
            @PathVariable Long eventId, @RequestParam EvaluationTargetType targetType, @RequestParam Long targetId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationService.summarizeEvaluationsByTarget(eventId, targetType, targetId));
    }
}
