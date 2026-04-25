package CS.back.domain.evaluation.controller;

import CS.back.domain.evaluation.dto.EvaluationAssignmentCreateRequestDto;
import CS.back.domain.evaluation.dto.EvaluationAssignmentResponseDto;
import CS.back.domain.evaluation.service.EvaluationAssignmentService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/events/{eventId}/evaluation-assignments")
public class EvaluationAssignmentController {

    private final EvaluationAssignmentService evaluationAssignmentService;

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @PostMapping
    public ResponseEntity<ApiResponse<EvaluationAssignmentResponseDto>> createAssignment(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestBody @Valid EvaluationAssignmentCreateRequestDto requestDto) {
        return ApiResponse.toResponseEntity(SuccessCode.OK,
                evaluationAssignmentService.createAssignment(memberId, eventId, requestDto));
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId) or @eventRoleAuth.hasJudgeRole(#memberId, #eventId)")
    @GetMapping
    public ResponseEntity<ApiResponse<List<EvaluationAssignmentResponseDto>>> getAssignments(
            @PathVariable Long eventId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationAssignmentService.getAssignments(eventId));
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId) or @eventRoleAuth.hasJudgeRole(#memberId, #eventId)")
    @PatchMapping("/{assignmentId}/deactivate")
    public ResponseEntity<ApiResponse<EvaluationAssignmentResponseDto>> deactivateAssignment(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @PathVariable Long assignmentId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationAssignmentService.deactivateAssignment(memberId, eventId, assignmentId));
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId) or @eventRoleAuth.hasJudgeRole(#memberId, #eventId)")
    @PatchMapping("/{assignmentId}/activate")
    public ResponseEntity<ApiResponse<EvaluationAssignmentResponseDto>> activateAssignment(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @PathVariable Long assignmentId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationAssignmentService.activateAssignment(memberId, eventId, assignmentId));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<List<EvaluationAssignmentResponseDto>>> getMyAssignments(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationAssignmentService.getMyAssignments(memberId, eventId));
    }
}
