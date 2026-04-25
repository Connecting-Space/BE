package CS.back.domain.evaluation.service;

import CS.back.domain.evaluation.dto.EvaluationAssignmentCreateRequestDto;
import CS.back.domain.evaluation.dto.EvaluationAssignmentResponseDto;
import CS.back.domain.evaluation.entity.EvaluationAssignment;
import CS.back.domain.evaluation.entity.EvaluationTemplate;
import CS.back.domain.evaluation.mapper.EvaluationAssignmentMapper;
import CS.back.domain.evaluation.repository.EvaluationAssignmentRepository;
import CS.back.domain.evaluation.repository.EvaluationItemRepository;
import CS.back.domain.evaluation.repository.EvaluationTemplateRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EvaluationAssignmentServiceImpl implements EvaluationAssignmentService {

    private final EvaluationAssignmentRepository evaluationAssignmentRepository;
    private final EvaluationTemplateRepository evaluationTemplateRepository;
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;

    @Transactional
    @Override
    public EvaluationAssignmentResponseDto createAssignment(Long memberId, Long eventId, EvaluationAssignmentCreateRequestDto requestDto) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        EvaluationTemplate template = evaluationTemplateRepository.findById(requestDto.getTemplateId())
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        Member judge = memberRepository.findById(requestDto.getJudgeMemberId())
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        boolean exists = evaluationAssignmentRepository.existsByEvent_IdAndEvaluationTemplate_IdAndJudgeMember_IdAndTargetTypeAndTargetIdAndActiveTrue(
                eventId, requestDto.getTemplateId(), requestDto.getJudgeMemberId(), requestDto.getTargetType(), requestDto.getTargetId()
        );

        if(exists) {
            throw new ApiException(ErrorCode.DUPLICATE_RESOURCE);
        }

        EvaluationAssignment evaluationAssignment = new EvaluationAssignment(
                event,
                template,
                judge,
                requestDto.getTargetType(),
                requestDto.getTargetId(),
                requestDto.isActive()
        );

        EvaluationAssignment saved = evaluationAssignmentRepository.save(evaluationAssignment);
        return EvaluationAssignmentMapper.toResponseDto(saved);
    }

    @Transactional
    @Override
    public EvaluationAssignmentResponseDto deactivateAssignment(Long memberId, Long eventId, Long assignmentId) {
        EvaluationAssignment assignment = evaluationAssignmentRepository.findByIdAndEvent_Id(assignmentId, eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        if(!assignment.isActive()) {
            return EvaluationAssignmentMapper.toResponseDto(assignment);
        }

        assignment.updateActive(false);
        return EvaluationAssignmentMapper.toResponseDto(assignment);
    }

    @Transactional
    @Override
    public EvaluationAssignmentResponseDto activateAssignment(Long memberId, Long eventId, Long assignmentId) {
        EvaluationAssignment assignment = evaluationAssignmentRepository.findByIdAndEvent_Id(assignmentId, eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        if(!assignment.isActive()) {
            return EvaluationAssignmentMapper.toResponseDto(assignment);
        }

        boolean exists = evaluationAssignmentRepository
                .existsByEvent_IdAndEvaluationTemplate_IdAndJudgeMember_IdAndTargetTypeAndTargetIdAndActiveTrue(
                        eventId, assignment.getEvaluationTemplate().getId(), assignment.getJudgeMember().getId(), assignment.getTargetType(), assignment.getTargetId()
                );

        if(exists) {
            throw new ApiException(ErrorCode.DUPLICATE_RESOURCE);
        }

        assignment.updateActive(true);
        return EvaluationAssignmentMapper.toResponseDto(assignment);
    }

    @Override
    public List<EvaluationAssignmentResponseDto> getAssignments(Long eventId) {
        if(!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }

        return evaluationAssignmentRepository.findByEvent_Id(eventId).stream()
                .map(EvaluationAssignmentMapper::toResponseDto)
                .toList();
    }

    @Override
    public List<EvaluationAssignmentResponseDto> getMyAssignments(Long memberId, Long eventId) {
        if(!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }

        return evaluationAssignmentRepository.findByJudgeMember_IdAndEvent_Id(memberId, eventId).stream()
                .map(EvaluationAssignmentMapper::toResponseDto)
                .toList();
    }


}
