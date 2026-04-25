package CS.back.domain.evaluation.service;

import CS.back.domain.evaluation.dto.EvaluationAssignmentCreateRequestDto;
import CS.back.domain.evaluation.dto.EvaluationAssignmentResponseDto;
import java.util.List;

public interface EvaluationAssignmentService {
    EvaluationAssignmentResponseDto createAssignment(Long memberId, Long eventId, EvaluationAssignmentCreateRequestDto requestDto);
    EvaluationAssignmentResponseDto deactivateAssignment(Long memberId, Long eventId, Long assignmentId);
    EvaluationAssignmentResponseDto activateAssignment(Long memberId, Long eventId, Long assignmentId);
    List<EvaluationAssignmentResponseDto> getAssignments(Long eventId);
    List<EvaluationAssignmentResponseDto> getMyAssignments(Long memberId, Long eventId);
}
