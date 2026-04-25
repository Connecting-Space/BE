package CS.back.domain.evaluation.service;

import CS.back.domain.evaluation.dto.EvaluationItemCreateRequestDto;
import CS.back.domain.evaluation.dto.EvaluationItemResponseDto;
import CS.back.domain.evaluation.dto.EvaluationItemUpdateRequestDto;
import java.util.List;

public interface EvaluationItemService {
    EvaluationItemResponseDto createItem(Long memberId, Long eventId, Long templateId, EvaluationItemCreateRequestDto requestDto);
    EvaluationItemResponseDto updateItem(Long memberId, Long eventId, Long templateId, Long itemId, EvaluationItemUpdateRequestDto requestDto);
    void deleteItem(Long memberId, Long eventId, Long templateId, Long itemId);
    List<EvaluationItemResponseDto> getItems(Long eventId, Long templateId);
}
