package CS.back.domain.analytics.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.service.BoothSessionViewService;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.service.EventSessionViewService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AnalyticsSessionRegressionTest {

    private final AnalyticsSessionAggregator aggregator =
            new AnalyticsSessionAggregator();

    private final LocalDateTime baseTime =
            LocalDateTime.of(2026, 12, 16, 12, 0, 0);

    // 1. 서로 다른 방문자가 같은 초에 조회한 경우
    @Test
    void differentActorsInSameSecondShouldBeSeparateSessions() {

        List<AnalyticsLog> logs = List.of(
                createLog(1L, "V:actor-a", 0),
                createLog(2L, "V:actor-b", 100),
                createLog(3L, "V:actor-c", 200)
        );

        assertEquals(
                3L,
                aggregator.countVisitorSessions(logs)
        );
    }

    // 2. 동일 방문자의 부스 반복 조회
    @Test
    void repeatedBoothViewsInSameBatchShouldCountOneSession() {

        AnalyticsLogRepository logRepository =
                mock(AnalyticsLogRepository.class);

        BoothRepository boothRepository =
                mock(BoothRepository.class);

        BoothSessionViewService service =
                new BoothSessionViewService(
                        logRepository,
                        boothRepository,
                        aggregator
                );

        List<AnalyticsLog> logs = List.of(
                createLog(1L, "V:actor-a", 0),
                createLog(2L, "V:actor-a", 100),
                createLog(3L, "V:actor-a", 200)
        );

        when(logRepository.findViewLogsByBoothActors(
                eq(1L),
                anyCollection(),
                eq(AnalyticsActionType.BOOTH_VIEW)
        )).thenReturn(logs);

        Map<Long, Integer> result =
                service.countNewBoothSessions(logs);

        assertEquals(
                1,
                result.getOrDefault(1L, 0).intValue()
        );
    }

    // 3. 동일 방문자의 이벤트 반복 조회
    @Test
    void repeatedEventViewsInSameBatchShouldCountOneSession() {

        AnalyticsLogRepository logRepository =
                mock(AnalyticsLogRepository.class);

        EventRepository eventRepository =
                mock(EventRepository.class);

        EventSessionViewService service =
                new EventSessionViewService(
                        logRepository,
                        eventRepository,
                        aggregator
                );

        List<AnalyticsLog> logs = List.of(
                createLog(1L, "V:actor-a", 0),
                createLog(2L, "V:actor-a", 100),
                createLog(3L, "V:actor-a", 200)
        );

        when(logRepository.findViewLogsByEventActors(
                eq(1L),
                anyCollection(),
                anyCollection()
        )).thenReturn(logs);

        Map<Long, Integer> result =
                service.countNewEventSessions(logs);

        assertEquals(
                1,
                result.getOrDefault(1L, 0).intValue()
        );
    }

    // 4. 15초 미만 간격의 조회는 중복 제거
    @Test
    void viewsWithin15SecondsShouldBeDeduplicated() {

        List<AnalyticsLog> logs = List.of(
                createLog(1L, "V:actor-a", 0),
                createLog(2L, "V:actor-a", 14999)
        );

        assertEquals(
                1,
                aggregator.dedupeViewRequestBursts(logs).size()
        );
    }

    // 5. 정확히 15초 경과한 조회는 정상 인정
    @Test
    void viewsAt15SecondsShouldNotBeDeduplicated() {

        List<AnalyticsLog> logs = List.of(
                createLog(1L, "V:actor-a", 0),
                createLog(2L, "V:actor-a", 15000)
        );

        assertEquals(
                2,
                aggregator.dedupeViewRequestBursts(logs).size()
        );
    }

    // 6. 30분 미만 간격의 조회는 기존 세션 유지
    @Test
    void viewsWithin30MinutesShouldBeOneSession() {

        List<AnalyticsLog> logs = List.of(
                createLog(1L, "V:actor-a", 0),
                createLog(2L, "V:actor-a", 1799999)
        );

        assertEquals(
                1L,
                aggregator.countVisitorSessions(logs)
        );
    }

    // 7. 정확히 30분 경과한 조회는 신규 세션 생성
    @Test
    void viewsAt30MinutesShouldBeSeparateSessions() {

        List<AnalyticsLog> logs = List.of(
                createLog(1L, "V:actor-a", 0),
                createLog(2L, "V:actor-a", 1800000)
        );

        assertEquals(
                2L,
                aggregator.countVisitorSessions(logs)
        );
    }

    // 8. 다음 배치에서 기존 방문자의 세션이 중복 증가하지 않음
    @Test
    void existingBoothSessionShouldNotIncreaseInNextBatch() {

        AnalyticsLogRepository logRepository =
                mock(AnalyticsLogRepository.class);

        BoothRepository boothRepository =
                mock(BoothRepository.class);

        BoothSessionViewService service =
                new BoothSessionViewService(
                        logRepository,
                        boothRepository,
                        aggregator
                );

        // 이전 배치에서 이미 저장 및 집계된 로그
        AnalyticsLog previousLog =
                createLog(1L, "V:actor-a", 0);

        // 현재 배치에서 새롭게 저장된 로그
        AnalyticsLog newLog =
                createLog(2L, "V:actor-a", 5000);

        when(logRepository.findViewLogsByBoothActors(
                eq(1L),
                anyCollection(),
                eq(AnalyticsActionType.BOOTH_VIEW)
        )).thenReturn(List.of(previousLog, newLog));

        Map<Long, Integer> result =
                service.countNewBoothSessions(List.of(newLog));

        assertEquals(
                0,
                result.getOrDefault(1L, 0).intValue()
        );
    }

    // 9. 조회 범위 제한으로 인한 신규 세션 누락 방지
    @Test
    void truncatedHistoryShouldNotLoseNewBoothSession() {

        AnalyticsLogRepository logRepository =
                mock(AnalyticsLogRepository.class);

        BoothRepository boothRepository =
                mock(BoothRepository.class);

        BoothSessionViewService service =
                new BoothSessionViewService(
                        logRepository,
                        boothRepository,
                        aggregator
                );

        // 12:00:00 — 최초 조회
        AnalyticsLog firstLog =
                createLog(1L, "V:actor-a", 0);

        // 12:00:10 — 중복 제거 대상
        AnalyticsLog duplicateLog =
                createLog(2L, "V:actor-a", 10000);

        // 12:30:05 — 신규 세션
        AnalyticsLog newLog =
                createLog(3L, "V:actor-a", 1805000);

        List<AnalyticsLog> allLogs = List.of(
                firstLog,
                duplicateLog,
                newLog
        );

        // 시간 제한 없이 해당 방문자의 전체 기록 반환
        when(logRepository.findViewLogsByBoothActors(
                eq(1L),
                anyCollection(),
                eq(AnalyticsActionType.BOOTH_VIEW)
        )).thenReturn(allLogs);

        // 전체 기록 기준으로는 세션 2개가 정상
        assertEquals(
                2L,
                aggregator.countVisitorSessions(allLogs)
        );

        Map<Long, Integer> result =
                service.countNewBoothSessions(List.of(newLog));

        // 이번 배치에서 신규 세션 1개 증가해야 함
        assertEquals(
                1,
                result.getOrDefault(1L, 0).intValue()
        );
    }

    // 테스트용 AnalyticsLog 생성 메서드
    private AnalyticsLog createLog(
            Long id,
            String actorKey,
            long offsetMillis
    ) {

        AnalyticsLog log = new AnalyticsLog();

        log.setId(id);
        log.setEventId(1L);
        log.setBoothId(1L);
        log.setActorKey(actorKey);
        log.setActionType(AnalyticsActionType.BOOTH_VIEW);

        ReflectionTestUtils.setField(
                log,
                "createdAt",
                baseTime.plusNanos(offsetMillis * 1_000_000)
        );

        return log;
    }
}