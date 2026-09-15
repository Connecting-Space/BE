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
        for (AnalyticsLog log : saved) {
            if (log.getActionType() == AnalyticsActionType.BOOTH_VIEW && log.getBoothId() != null) {
                boothRepository.incrementViewCount(log.getBoothId());
                boothRepository.increaseVisitorsCount(log.getBoothId());
                boothSessionViewService.recordBoothViewIfNewSession(log);
            }
            if (log.getActionType() == AnalyticsActionType.EVENT_VIEW && log.getEventId() != null) {
                eventRepository.incrementViewCount(log.getEventId());
            }
            if (log.getEventId() != null) {
                eventSessionViewService.recordEventViewIfNewSession(log);
            }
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
        log.setDeviceType(command.deviceType() != null ? command.deviceType() : AnalyticsDeviceType.UNKNOWN);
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
