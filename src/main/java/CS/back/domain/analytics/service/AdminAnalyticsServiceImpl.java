package CS.back.domain.analytics.service;

import CS.back.domain.analytics.dto.AdminAnalyticsLogItemDto;
import CS.back.domain.analytics.dto.AdminAnalyticsLogPageResponseDto;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.global.util.ApiDateTimeFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminAnalyticsServiceImpl implements AdminAnalyticsService {

    private final AnalyticsLogRepository analyticsLogRepository;

    @Override
    public AdminAnalyticsLogPageResponseDto getLogs(
            Long eventId,
            Long boothId,
            AnalyticsActionType actionType,
            Long memberId,
            String visitorUuid,
            String actorKey,
            int page,
            int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 200);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<AnalyticsLog> logPage =
                analyticsLogRepository.findAllWithFilters(
                        eventId,
                        boothId,
                        actionType,
                        memberId,
                        normalize(visitorUuid),
                        normalize(actorKey),
                        pageable);

        return AdminAnalyticsLogPageResponseDto.builder()
                .content(logPage.getContent().stream().map(this::toItemDto).toList())
                .page(logPage.getNumber())
                .size(logPage.getSize())
                .totalElements(logPage.getTotalElements())
                .totalPages(logPage.getTotalPages())
                .hasNext(logPage.hasNext())
                .build();
    }

    private AdminAnalyticsLogItemDto toItemDto(AnalyticsLog log) {
        return AdminAnalyticsLogItemDto.builder()
                .id(log.getId())
                .eventId(log.getEventId())
                .boothId(log.getBoothId())
                .actionType(log.getActionType())
                .memberId(log.getMemberId())
                .visitorUuid(log.getVisitorUuid())
                .actorKey(log.getActorKey())
                .targetKey(log.getTargetKey())
                .createdAt(ApiDateTimeFormat.format(log.getCreatedAt()))
                .build();
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
