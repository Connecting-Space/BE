package CS.back.domain.analytics.service;

import CS.back.domain.analytics.dto.AnalyticsTrackCommand;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsDeviceType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.service.BoothSessionViewService;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.service.EventSessionViewService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AnalyticsTrackBatchProcessor {

    private final AnalyticsLogRepository analyticsLogRepository;
    private final BoothRepository boothRepository;
    private final BoothSessionViewService boothSessionViewService;
    private final EventSessionViewService eventSessionViewService;
    private final EventRepository eventRepository;

    @Transactional
    public void processBatch(List<AnalyticsTrackCommand> commands) {
        if (commands == null || commands.isEmpty()) {
            return;
        }

        List<AnalyticsLog> logs = new ArrayList<>(commands.size());

        for (AnalyticsTrackCommand command : commands) {
            logs.add(toEntity(command));
        }

        // 1. Analytics 로그 저장
        List<AnalyticsLog> saved = analyticsLogRepository.saveAll(logs);

        Map<Long, Integer> boothViewCounts = new LinkedHashMap<>();
        Map<Long, Integer> eventViewCounts = new LinkedHashMap<>();

        // 2. 대상별 일반 조회수 합산
        for (AnalyticsLog log : saved) {

            if (log.getActionType() == AnalyticsActionType.BOOTH_VIEW
                    && log.getBoothId() != null) {

                boothViewCounts.merge(
                        log.getBoothId(), 1, Integer::sum
                );
            }

            if (log.getActionType() == AnalyticsActionType.EVENT_VIEW
                    && log.getEventId() != null) {

                eventViewCounts.merge(
                        log.getEventId(), 1, Integer::sum
                );
            }
        }

        // 3. 일반 카운트 일괄 UPDATE
        for (AnalyticsLog log : saved) {

            if (log.getActionType() == AnalyticsActionType.BOOTH_VIEW
                    && log.getBoothId() != null) {

                Long boothId = log.getBoothId();
                Integer delta = boothViewCounts.remove(boothId);

                if (delta != null) {
                    boothRepository.increaseViewAndVisitorsCount(
                            boothId, delta
                    );
                }
            }

            if (log.getActionType() == AnalyticsActionType.EVENT_VIEW
                    && log.getEventId() != null) {

                Long eventId = log.getEventId();
                Integer delta = eventViewCounts.remove(eventId);

                if (delta != null) {
                    eventRepository.increaseViewCount(
                            eventId, delta
                    );
                }
            }
        }

        // 4. 배치 단위 세션 일괄 SELECT 및 증가량 집계
        Map<Long, Integer> boothSessionCounts =
                boothSessionViewService.countNewBoothSessions(saved);

        Map<Long, Integer> eventSessionCounts =
                eventSessionViewService.countNewEventSessions(saved);

        // 5. 부스 세션 카운트 일괄 UPDATE
        for (Map.Entry<Long, Integer> entry
                : boothSessionCounts.entrySet()) {

            boothRepository.increaseCooldownViewCount(
                    entry.getKey(),
                    entry.getValue()
            );
        }

        // 6. 이벤트 세션 카운트 일괄 UPDATE
        for (Map.Entry<Long, Integer> entry
                : eventSessionCounts.entrySet()) {

            eventRepository.increaseCooldownViewCount(
                    entry.getKey(),
                    entry.getValue()
            );
        }
    }

    private AnalyticsLog toEntity(AnalyticsTrackCommand command) {
        AnalyticsLog log = new AnalyticsLog();

        log.recordOccurrence(command.occurredAt());

        log.setEventId(command.eventId());
        log.setBoothId(command.boothId());
        log.setMemberId(command.memberId());
        log.setVisitorUuid(normalize(command.visitorUuid()));
        log.setActionType(command.actionType());
        log.setTargetKey(normalize(command.targetKey()));
        log.setActorKey(command.actorKey());
        log.setClientIp(normalize(command.clientIp()));

        log.setDeviceType(
                command.deviceType() != null
                        ? command.deviceType()
                        : AnalyticsDeviceType.UNKNOWN
        );

        return log;
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();

        return trimmed.isEmpty() ? null : trimmed;
    }
}
