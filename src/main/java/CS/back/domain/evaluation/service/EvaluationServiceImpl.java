package CS.back.domain.evaluation.service;

import CS.back.domain.evaluation.dto.EvaluationResponseDto;
import CS.back.domain.evaluation.dto.EvaluationResponseRequestDto;
import CS.back.domain.evaluation.dto.EvaluationSubmitRequestDto;
import CS.back.domain.evaluation.dto.EvaluationSummaryResponseDto;
import CS.back.domain.evaluation.entity.Evaluation;
import CS.back.domain.evaluation.entity.EvaluationItem;
import CS.back.domain.evaluation.entity.EvaluationItemType;
import CS.back.domain.evaluation.entity.EvaluationResponse;
import CS.back.domain.evaluation.entity.EvaluationStatus;
import CS.back.domain.evaluation.entity.EvaluationTargetType;
import CS.back.domain.evaluation.entity.EvaluationTemplate;
import CS.back.domain.evaluation.mapper.EvaluationMapper;
import CS.back.domain.evaluation.repository.EvaluationAssignmentRepository;
import CS.back.domain.evaluation.repository.EvaluationItemRepository;
import CS.back.domain.evaluation.repository.EvaluationRepository;
import CS.back.domain.evaluation.repository.EvaluationResponseRepository;
import CS.back.domain.evaluation.repository.EvaluationTemplateRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EvaluationServiceImpl implements EvaluationService {

    private final EvaluationAssignmentRepository evaluationAssignmentRepository;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationResponseRepository evaluationResponseRepository;
    private final EvaluationItemRepository evaluationItemRepository;
    private final EvaluationTemplateRepository evaluationTemplateRepository;
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;

    @Transactional
    @Override
    public EvaluationResponseDto submitEvaluation(Long memberId, Long eventId, EvaluationSubmitRequestDto requestDto) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        Member judge = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        EvaluationTemplate template = evaluationTemplateRepository.findById(requestDto.getTemplateId())
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        boolean assigned = evaluationAssignmentRepository
                .existsByEvent_IdAndEvaluationTemplate_IdAndJudgeMember_IdAndTargetTypeAndTargetIdAndActiveTrue(
                        eventId, requestDto.getTemplateId(), memberId, requestDto.getTargetType(),
                        requestDto.getTargetId()
                );

        if (!assigned) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }

        List<EvaluationItem> items =
                evaluationItemRepository.findByEvaluationTemplate_Id(template.getId());

        Map<Long, EvaluationItem> itemMap = items.stream()
                .collect(Collectors.toMap(EvaluationItem::getId, Function.identity()));

        Evaluation evaluation = new Evaluation(
                event, template, judge, requestDto.getTargetType(), requestDto.getTargetId(), requestDto.getStatus()
        );

        evaluation.updateOverallComment(requestDto.getOverallComment());

        Evaluation savedEvaluation = evaluationRepository.save(evaluation);

        BigDecimal totalScore = BigDecimal.ZERO;

        for (EvaluationResponseRequestDto responseRequestDto : requestDto.getResponses()) {
            EvaluationItem item = itemMap.get(responseRequestDto.getItemId());
            if (item == null) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }

            validateResponseByType(item, responseRequestDto);

            EvaluationResponse response = new EvaluationResponse(
                    savedEvaluation,
                    item,
                    responseRequestDto.getScoreValue(),
                    responseRequestDto.getBooleanValue(),
                    responseRequestDto.getTextValue()
            );
            evaluationResponseRepository.save(response);

            if (item.getType() == EvaluationItemType.SCORE && responseRequestDto.getScoreValue() != null) {
                totalScore = totalScore.add(responseRequestDto.getScoreValue());
            }
        }

        savedEvaluation.updateTotalScore(totalScore);

        return getEvaluationResponse(savedEvaluation.getId(), eventId);
    }

    @Transactional
    @Override
    public EvaluationResponseDto updateEvaluation(Long memberId, Long eventId, Long evaluationId, EvaluationSubmitRequestDto requestDto) {
        Evaluation evaluation = evaluationRepository.findByIdAndEvent_Id(evaluationId, eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        if(!evaluation.getJudgeMember().getId().equals(memberId)){
            throw new ApiException(ErrorCode.FORBIDDEN);
        }

        if (!evaluation.getEvaluationTemplate().getId().equals(requestDto.getTemplateId())) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }

        if (!evaluation.getTargetType().equals(requestDto.getTargetType()) || !evaluation.getTargetId().equals(requestDto.getTargetId())) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }

        if(evaluation.getEvaluationStatus() == EvaluationStatus.COMPLETED && requestDto.getStatus() == EvaluationStatus.IN_PROGRESS) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }

        validateAssignment(eventId, requestDto.getTemplateId(), memberId, requestDto.getTargetType(), requestDto.getTargetId());

        Map<Long, EvaluationItem> itemMap = getItemMap(requestDto.getTemplateId());

        evaluationResponseRepository.deleteByEvaluation_Id(evaluationId);

        evaluation.updateStatus(requestDto.getStatus());
        evaluation.updateOverallComment(requestDto.getOverallComment());

        BigDecimal totalScore = saveResponsesAndCalculateScore(evaluation, requestDto, itemMap);
        evaluation.updateTotalScore(totalScore);

        return getEvaluationResponse(evaluation.getId(), eventId);
    }

    @Override
    public List<EvaluationResponseDto> getEvaluationsByEvent(Long eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }

        return evaluationRepository.findByEvent_Id(eventId).stream()
                .map(evaluation -> getEvaluationResponse(evaluation.getId(), eventId))
                .toList();
    }

    @Override
    public List<EvaluationResponseDto> getMyEvaluations(Long memberId, Long eventId) {
        if(!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }

        return evaluationRepository.findByEvent_IdAndJudgeMember_Id(eventId, memberId).stream()
                .map(evaluation -> getEvaluationResponse(evaluation.getId(), eventId))
                .toList();
    }

    @Override
    public EvaluationSummaryResponseDto summarizeEvaluationsByTarget (Long eventId, EvaluationTargetType targetType, Long targetId) {
        if (!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }

        List<Evaluation> evaluations =
                evaluationRepository.findByEvent_IdAndTargetTypeAndTargetId(eventId, targetType, targetId);

        List<Evaluation> submittedEvaluations = evaluations.stream()
                .filter(evaluation -> evaluation.getEvaluationStatus() == EvaluationStatus.COMPLETED)
                .filter(evaluation -> evaluation.getTotalScore() != null)
                .toList();

        if(submittedEvaluations.isEmpty()) {
            return new EvaluationSummaryResponseDto(
                    eventId,
                    targetType,
                    targetId,
                    0,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO
            );
        }

        BigDecimal totalScoreSum = submittedEvaluations.stream()
                .map(Evaluation::getTotalScore)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal averageScore = totalScoreSum.divide(
                BigDecimal.valueOf(submittedEvaluations.size()),
                2,
                RoundingMode.HALF_UP
        );

        BigDecimal highestScore = submittedEvaluations.stream()
                .map(Evaluation::getTotalScore)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);

        BigDecimal lowestScore = submittedEvaluations.stream()
                .map(Evaluation::getTotalScore)
                .min(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);

        return new EvaluationSummaryResponseDto(
                eventId,
                targetType,
                targetId,
                submittedEvaluations.size(),
                totalScoreSum,
                averageScore,
                highestScore,
                lowestScore
        );
    }

    private void validateAssignment (Long eventId, Long templateId, Long memberId, EvaluationTargetType targetType, Long targetId) {
        boolean assigned = evaluationAssignmentRepository
                .existsByEvent_IdAndEvaluationTemplate_IdAndJudgeMember_IdAndTargetTypeAndTargetIdAndActiveTrue(
                        eventId, templateId, memberId, targetType, targetId
                );

        if (!assigned) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }
    }

    private Map<Long, EvaluationItem> getItemMap(Long templateId) {
        List<EvaluationItem> items = evaluationItemRepository.findByEvaluationTemplate_Id(templateId);

        return items.stream()
                .collect(Collectors.toMap(EvaluationItem::getId, Function.identity()));
    }

    private BigDecimal saveResponsesAndCalculateScore(Evaluation evaluation,  EvaluationSubmitRequestDto requestDto, Map<Long, EvaluationItem> itemMap) {
        BigDecimal totalScore = BigDecimal.ZERO;

        for(EvaluationResponseRequestDto responseRequestDto : requestDto.getResponses()) {
            EvaluationItem item = itemMap.get(responseRequestDto.getItemId());
            if(item == null) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }

            validateResponseByType(item, responseRequestDto);

            EvaluationResponse response = new EvaluationResponse(
                    evaluation, item, responseRequestDto.getScoreValue(), responseRequestDto.getBooleanValue(), responseRequestDto.getTextValue()
            );
            evaluationResponseRepository.save(response);

            if(item.getType() == EvaluationItemType.SCORE && responseRequestDto.getScoreValue() != null){
                totalScore = totalScore.add(responseRequestDto.getScoreValue());
            }
        }

        return totalScore;
    }

    private void validateResponseByType(EvaluationItem item, EvaluationResponseRequestDto dto) {
        if(item.getType() == EvaluationItemType.SCORE) {
            if(dto.getBooleanValue()) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }

            if(item.getMinScore() != null && dto.getScoreValue().compareTo(item.getMinScore()) > 0) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }

            if(item.getMaxScore() != null && dto.getScoreValue().compareTo(item.getMaxScore()) > 0) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }
        }

        if(item.getType() == EvaluationItemType.BOOLEAN) {
            if(dto.getBooleanValue() == null) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }
        }

        if(item.getType() == EvaluationItemType.TEXT) {
            if(item.isRequired() && dto.getTextValue() == null || dto.getTextValue().isBlank()) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }
        }
    }

    private EvaluationResponseDto getEvaluationResponse(Long evaluationId, Long eventId) {
        Evaluation evaluation = evaluationRepository.findByIdAndEvent_Id(evaluationId, eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        List<EvaluationResponse> responses =
                evaluationResponseRepository.findByEvaluation_Id(evaluationId);

        return EvaluationMapper.toResponseDto(evaluation, responses);
    }
}
