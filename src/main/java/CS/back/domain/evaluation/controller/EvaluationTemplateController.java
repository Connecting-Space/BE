package CS.back.domain.evaluation.controller;

import CS.back.domain.evaluation.dto.EvaluationTemplateCreateRequestDto;
import CS.back.domain.evaluation.dto.EvaluationTemplateResponseDto;
import CS.back.domain.evaluation.service.EvaluationTemplateService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/events/{eventId}/evaluation-templates")
public class EvaluationTemplateController {

    private final EvaluationTemplateService evaluationTemplateService;

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @PostMapping
    public ResponseEntity<ApiResponse<EvaluationTemplateResponseDto>> createTemplate(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestBody @Valid EvaluationTemplateCreateRequestDto requestDto) {
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, evaluationTemplateService.createTemplate(memberId, eventId, requestDto));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<EvaluationTemplateResponseDto>>> getTemplates(
            @PathVariable Long eventId){
           return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationTemplateService.getTemplates(eventId));
    }
}
