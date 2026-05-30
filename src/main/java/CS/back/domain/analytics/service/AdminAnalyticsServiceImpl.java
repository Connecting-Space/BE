package CS.back.domain.analytics.service;

import CS.back.domain.analytics.dto.AdminAnalyticsLogItemDto;
import CS.back.domain.analytics.dto.AdminAnalyticsLogPageResponseDto;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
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

    private static final DateTimeFormatter CREATED_AT_API =
            DateTimeFormatter.ISO_OFFSET_DATE_TIME;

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
                .createdAt(formatCreatedAtForApi(log.getCreatedAt()))
                .build();
    }

    /** JPA LocalDateTime = UTC wall clock (no zone in DB). Serialize with Z for FE. */
    private static String formatCreatedAtForApi(LocalDateTime createdAt) {
        if (createdAt == null) {
            return null;
        }
        return createdAt.atOffset(ZoneOffset.UTC).format(CREATED_AT_API);
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
