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
import java.util.List;
import java.util.HashMap;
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

        List<AnalyticsLog> saved = analyticsLogRepository.saveAll(logs);

        Map<Long, Integer> boothViewCounts = new HashMap<>();
        Map<Long, Integer> eventViewCounts = new HashMap<>();

        // 신규 세션 증가량 합산용 Map
        Map<Long, Integer> boothSessionCounts = new HashMap<>();
        Map<Long, Integer> eventSessionCounts = new HashMap<>();

        // 1. 대상별 일반 조회수 합산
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

        // 2. 일반 조회수 반영 및 신규 세션 증가량 합산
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

                // 즉시 UPDATE하지 않고 증가량만 합산
                if (boothSessionViewService.isNewBoothSession(log)) {
                    boothSessionCounts.merge(
                            boothId, 1, Integer::sum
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

            if (log.getEventId() != null
                    && eventSessionViewService.isNewEventSession(log)) {

                eventSessionCounts.merge(
                        log.getEventId(), 1, Integer::sum
                );
            }
        }

        // 3. 부스 세션 카운트 일괄 UPDATE
        for (Map.Entry<Long, Integer> entry
                : boothSessionCounts.entrySet()) {

            boothRepository.increaseCooldownViewCount(
                    entry.getKey(),
                    entry.getValue()
            );
        }

        // 4. 이벤트 세션 카운트 일괄 UPDATE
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