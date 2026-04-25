package CS.back.domain.evaluation.service;

import CS.back.domain.evaluation.dto.EvaluationItemCreateRequestDto;
import CS.back.domain.evaluation.dto.EvaluationItemResponseDto;
import CS.back.domain.evaluation.dto.EvaluationItemUpdateRequestDto;
import CS.back.domain.evaluation.entity.EvaluationItem;
import CS.back.domain.evaluation.entity.EvaluationItemType;
import CS.back.domain.evaluation.entity.EvaluationTemplate;
import CS.back.domain.evaluation.mapper.EvaluationItemMapper;
import CS.back.domain.evaluation.repository.EvaluationItemRepository;
import CS.back.domain.evaluation.repository.EvaluationTemplateRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EvaluationItemServiceImpl implements EvaluationItemService {
    private final EvaluationItemRepository evaluationItemRepository;
    private final EvaluationTemplateRepository evaluationTemplateRepository;

    @Transactional
    @Override
    public EvaluationItemResponseDto createItem(Long memberId, Long eventId, Long templateId, EvaluationItemCreateRequestDto requestDto) {
        EvaluationTemplate template = evaluationTemplateRepository.findByIdAndEvent_Id(templateId, eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        validateItemRequest(requestDto.getType(), requestDto.getMinScore(), requestDto.getMaxScore(), requestDto.isAllowDecimal(), requestDto.getDecimalPlaces());

        EvaluationItem item = new EvaluationItem(
                template,
                requestDto.getName(),
                requestDto.getDescription(),
                requestDto.getType(),
                requestDto.isRequired(),
                requestDto.getMinScore(),
                requestDto.getMaxScore(),
                requestDto.isAllowDecimal(),
                requestDto.getDecimalPlaces(),
                requestDto.getBooleanTrueLabel(),
                requestDto.getBooleanFalseLabel(),
                requestDto.getWeight(),
                requestDto.isActive()
        );

        EvaluationItem saved = evaluationItemRepository.save(item);
        return EvaluationItemMapper.toResponseDto(saved);
    }

    @Transactional
    @Override
    public EvaluationItemResponseDto updateItem(Long memberId, Long eventId, Long templateId, Long itemId, EvaluationItemUpdateRequestDto requestDto) {
        evaluationTemplateRepository.findByIdAndEvent_Id(templateId, eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        EvaluationItem item = evaluationItemRepository.findByIdAndEvaluationTemplate_Id(itemId, templateId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        validateItemRequest(requestDto.getType(), requestDto.getMinScore(), requestDto.getMaxScore(), requestDto.isAllowDecimal(), requestDto.getDecimalPlaces());

        item.updateItem(
                requestDto.getName(),
                requestDto.getDescription(),
                requestDto.getType(),
                requestDto.isRequired(),
                requestDto.getMinScore(),
                requestDto.getMaxScore(),
                requestDto.isAllowDecimal(),
                requestDto.getDecimalPlaces(),
                requestDto.getBooleanTrueLabel(),
                requestDto.getBooleanFalseLabel(),
                requestDto.getWeight(),
                requestDto.isActive()
        );

        return EvaluationItemMapper.toResponseDto(item);
    }

    @Transactional
    @Override
    public void deleteItem(Long memberId, Long eventId, Long templateId, Long evaluationItemId) {
        evaluationTemplateRepository.findByIdAndEvent_Id(evaluationItemId, eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        EvaluationItem item = evaluationItemRepository.findByIdAndEvaluationTemplate_Id(evaluationItemId, templateId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        evaluationItemRepository.delete(item);
    }

    @Override
    public List<EvaluationItemResponseDto> getItems(Long eventId, Long templateId) {
        evaluationTemplateRepository.findByIdAndEvent_Id(templateId, eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST));

        return evaluationItemRepository.findByEvaluationTemplate_Id(templateId).stream()
                .map(EvaluationItemMapper::toResponseDto)
                .toList();
    }

    private void validateItemRequest(EvaluationItemType type, BigDecimal minScore, BigDecimal maxScore, boolean allowDecimal, Integer decimalPlaces) {
        if( type == EvaluationItemType.SCORE) {
            if(maxScore == null) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }

            if(minScore != null && minScore.compareTo(maxScore) > 0) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }

            if (!allowDecimal && decimalPlaces != null) {
                throw new ApiException(ErrorCode.INVALID_REQUEST);
            }
        }
    }
}

