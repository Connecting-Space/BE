package CS.back.domain.evaluation.service;

import CS.back.domain.evaluation.dto.EvaluationTemplateCreateRequestDto;
import CS.back.domain.evaluation.dto.EvaluationTemplateResponseDto;
import CS.back.domain.evaluation.entity.EvaluationTemplate;
import CS.back.domain.evaluation.mapper.EvaluationTemplateMapper;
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
public class EvaluationTemplateServiceImpl implements EvaluationTemplateService {
    private final EvaluationTemplateRepository evaluationTemplateRepository;
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;

    @Transactional
    @Override
    public EvaluationTemplateResponseDto createTemplate(Long memberId, Long eventId, EvaluationTemplateCreateRequestDto requestDto) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        EvaluationTemplate template = new EvaluationTemplate(
                event,
                requestDto.getName(),
                requestDto.getDescription(),
                requestDto.isActive(),
                member
        );

        EvaluationTemplate saved = evaluationTemplateRepository.save(template);
        return EvaluationTemplateMapper.toResponseDto(saved);
    }

    @Override
    public List<EvaluationTemplateResponseDto> getTemplates(Long eventId) {
        if(!eventRepository.existsById(eventId))
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);

        return evaluationTemplateRepository.findByEvent_Id(eventId).stream()
                .map(EvaluationTemplateMapper::toResponseDto)
                .toList();
    }
}
