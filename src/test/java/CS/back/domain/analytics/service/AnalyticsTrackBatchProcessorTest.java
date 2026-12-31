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
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AnalyticsTrackBatchProcessorTest {

    @Test
    void commandsCaptureServerTimeBeforeQueueing() {
        LocalDateTime before = LocalDateTime.now(ZoneOffset.UTC);
        AnalyticsTrackCommand command = new AnalyticsTrackCommand(1L, 1L, null, "visitor", "V:test",
                AnalyticsActionType.BOOTH_VIEW, null, null, AnalyticsDeviceType.DESKTOP);
        LocalDateTime after = LocalDateTime.now(ZoneOffset.UTC);
        assertFalse(command.occurredAt().isBefore(before));
        assertFalse(command.occurredAt().isAfter(after));
    }

    @Test
    void delayedBatchUsesOriginalTimesForBurstAndSessionAggregation() {
        AnalyticsLogRepository logs = mock(AnalyticsLogRepository.class);
        BoothRepository booths = mock(BoothRepository.class);
        EventRepository events = mock(EventRepository.class);
        BoothSessionViewService boothSessions = mock(BoothSessionViewService.class);
        EventSessionViewService eventSessions = mock(EventSessionViewService.class);
        AnalyticsTrackBatchProcessor processor = new AnalyticsTrackBatchProcessor(
                logs, booths, boothSessions, eventSessions, events);
        AtomicReference<List<AnalyticsLog>> saved = new AtomicReference<>();
        when(logs.saveAll(anyList())).thenAnswer(call -> {
            List<AnalyticsLog> entities = call.getArgument(0);
            for (int i = 0; i < entities.size(); i++) {
                entities.get(i).setId((long) i + 1);
            }
            saved.set(List.copyOf(entities));
            return entities;
        });
        when(boothSessions.countNewBoothSessions(anyList())).thenReturn(Map.of());
        when(eventSessions.countNewEventSessions(anyList())).thenReturn(Map.of());
        LocalDateTime first = LocalDateTime.of(2026, 1, 1, 0, 0);
        processor.processBatch(List.of(command(first), command(first.plusSeconds(10)),
                command(first.plusMinutes(30).plusSeconds(5))));

        List<AnalyticsLog> entities = saved.get();
        assertEquals(first, entities.getFirst().getCreatedAt());
        assertEquals(first.plusSeconds(10), entities.get(1).getCreatedAt());
        assertEquals(first.plusMinutes(30).plusSeconds(5), entities.get(2).getCreatedAt());
        AnalyticsSessionAggregator aggregator = new AnalyticsSessionAggregator();
        assertEquals(2, aggregator.dedupeViewRequestBursts(entities).size());
        assertEquals(2, aggregator.countVisitorSessions(entities));
        verify(boothSessions).countNewBoothSessions(entities);
        verify(eventSessions).countNewEventSessions(entities);
    }

    private AnalyticsTrackCommand command(LocalDateTime occurredAt) {
        return new AnalyticsTrackCommand(1L, 1L, null, "visitor", "V:visitor",
                AnalyticsActionType.BOOTH_VIEW, null, null, AnalyticsDeviceType.DESKTOP, occurredAt);
    }
}
