package CS.back.domain.analytics.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class IncrementalVisitorSessionCounterTest {

    private final AnalyticsSessionAggregator aggregator =
            new AnalyticsSessionAggregator();

    private static final String ACTOR = "V:actor-a";

    private static final LocalDateTime BASE_TIME =
            LocalDateTime.of(2026, 12, 16, 12, 0);

    // 1. 최초 방문은 신규 세션으로 집계
    @Test
    void firstVisitShouldCreateSession() {

        List<AnalyticsLog> logs = List.of(
                boothLog(1, 0)
        );

        assertBoothSessions(logs, 1);
    }

    // 2. 15초 미만의 조회는 중복 제거
    @Test
    void viewsWithin15SecondsShouldBeDeduplicated() {

        List<AnalyticsLog> logs = List.of(
                boothLog(1, 0),
                boothLog(2, 14_999),
                boothLog(3, 1_800_000)
        );

        assertBoothSessions(logs, 2);
    }

    // 3. 정확히 15초가 지나면 유효 조회로 인정
    @Test
    void viewsAt15SecondsShouldBeAccepted() {

        List<AnalyticsLog> logs = List.of(
                boothLog(1, 0),
                boothLog(2, 15_000),
                boothLog(3, 1_800_000)
        );

        assertBoothSessions(logs, 1);
    }

    // 4. 마지막 유효 조회 이후 30분 미만이면 기존 세션
    @Test
    void viewsWithin30MinutesShouldBeOneSession() {

        List<AnalyticsLog> logs = List.of(
                boothLog(1, 0),
                boothLog(2, 1_799_999)
        );

        assertBoothSessions(logs, 1);
    }

    // 5. 정확히 30분이 지나면 신규 세션
    @Test
    void viewsAt30MinutesShouldCreateNewSession() {

        List<AnalyticsLog> logs = List.of(
                boothLog(1, 0),
                boothLog(2, 1_800_000)
        );

        assertBoothSessions(logs, 2);
    }

    // 6. 여러 배치에서 기존 상태가 유지되는지 확인
    @Test
    void stateShouldBePreservedAcrossBatches() {

        IncrementalVisitorSessionCounter counter =
                newBoothCounter();

        List<AnalyticsLog> firstBatch = List.of(
                boothLog(1, 0),
                boothLog(2, 10_000)
        );

        List<AnalyticsLog> secondBatch = List.of(
                boothLog(3, 15_000),
                boothLog(4, 1_815_000),
                boothLog(5, 1_820_000)
        );

        long firstDelta = count(counter, firstBatch);
        long secondDelta = count(counter, secondBatch);

        assertEquals(1L, firstDelta);
        assertEquals(1L, secondDelta);

        List<AnalyticsLog> allLogs =
                new ArrayList<>(firstBatch);

        allLogs.addAll(secondBatch);

        assertEquals(
                aggregator.countVisitorSessions(allLogs),
                firstDelta + secondDelta
        );
    }

    // 7. 같은 이벤트의 서로 다른 부스는
    // 각각 독립적으로 중복 제거
    @Test
    void differentBoothsShouldHaveSeparateBurstStates() {

        List<AnalyticsLog> logs = List.of(
                createLog(
                        1, 0,
                        AnalyticsActionType.BOOTH_VIEW,
                        1L, null
                ),
                createLog(
                        2, 1_000,
                        AnalyticsActionType.BOOTH_VIEW,
                        2L, null
                ),
                createLog(
                        3, 1_800_000,
                        AnalyticsActionType.BOOTH_VIEW,
                        1L, null
                )
        );

        assertEventSessions(logs, 1);
    }

    // 8. 이벤트·부스·게시글 조회 유형을
    // 각각 독립적으로 중복 제거
    @Test
    void mixedViewActionsShouldMatchOriginalAggregator() {

        List<AnalyticsLog> logs = List.of(
                createLog(
                        1, 0,
                        AnalyticsActionType.EVENT_VIEW,
                        null, null
                ),
                createLog(
                        2, 1_000,
                        AnalyticsActionType.BOOTH_VIEW,
                        1L, null
                ),
                createLog(
                        3, 2_000,
                        AnalyticsActionType.BOARD_VIEW,
                        null, "board-a"
                ),
                createLog(
                        4, 3_000,
                        AnalyticsActionType.BOARD_VIEW,
                        null, "board-b"
                ),
                createLog(
                        5, 4_000,
                        AnalyticsActionType.BOARD_VIEW,
                        null, " board-b "
                ),
                createLog(
                        6, 1_803_000,
                        AnalyticsActionType.EVENT_VIEW,
                        null, null
                )
        );

        assertEventSessions(logs, 2);
    }

    // 9. 다양한 시간 간격의 로그를 생성하고
    // 매 배치마다 기존 알고리즘과 결과 비교
    @Test
    void randomLogsShouldMatchOriginalAggregator() {

        Random random = new Random(42);

        IncrementalVisitorSessionCounter counter =
                newBoothCounter();

        long[] intervals = {
                0,
                1,
                5_000,
                14_999,
                15_000,
                60_000,
                1_799_999,
                1_800_000
        };

        List<AnalyticsLog> logs = new ArrayList<>();

        long offsetMillis = 0;
        long incrementalSessions = 0;

        for (int i = 1; i <= 300; i++) {

            offsetMillis += intervals[
                    random.nextInt(intervals.length)
                    ];

            AnalyticsLog log =
                    boothLog(i, offsetMillis);

            logs.add(log);

            incrementalSessions += counter.accept(log);

            // 25건마다 기존 알고리즘과 결과 비교
            if (i % 25 == 0) {

                assertEquals(
                        aggregator.countVisitorSessions(logs),
                        incrementalSessions,
                        "Mismatch at log " + i
                );
            }
        }
    }

    // 10. 순서가 뒤바뀐 로그는 정상 처리로 간주하지 않음
    @Test
    void outOfOrderLogsShouldBeRejected() {

        IncrementalVisitorSessionCounter counter =
                newBoothCounter();

        assertEquals(
                1,
                counter.accept(boothLog(1, 10_000))
        );

        // 이전 로그보다 더 과거의 기록
        assertThrows(
                IllegalArgumentException.class,
                () -> counter.accept(boothLog(2, 5_000))
        );

        // 동일한 시각과 ID의 중복 처리
        assertThrows(
                IllegalArgumentException.class,
                () -> counter.accept(boothLog(1, 10_000))
        );

        // 잘못된 요청 이후 정상 요청 처리 확인
        assertEquals(
                0,
                counter.accept(boothLog(3, 20_000))
        );
    }

    // ------------------------------
    // 테스트 공통 메서드
    // ------------------------------

    private IncrementalVisitorSessionCounter newBoothCounter() {

        return new IncrementalVisitorSessionCounter(
                IncrementalVisitorSessionCounter.Scope.BOOTH,
                1L,
                ACTOR
        );
    }

    private long count(
            IncrementalVisitorSessionCounter counter,
            List<AnalyticsLog> logs) {

        long result = 0;

        for (AnalyticsLog log : logs) {
            result += counter.accept(log);
        }

        return result;
    }

    private void assertBoothSessions(
            List<AnalyticsLog> logs,
            long expected) {

        long original =
                aggregator.countVisitorSessions(logs);

        long incremental =
                count(newBoothCounter(), logs);

        assertEquals(expected, original);
        assertEquals(expected, incremental);
        assertEquals(original, incremental);
    }

    private void assertEventSessions(
            List<AnalyticsLog> logs,
            long expected) {

        IncrementalVisitorSessionCounter counter =
                new IncrementalVisitorSessionCounter(
                        IncrementalVisitorSessionCounter.Scope.EVENT,
                        1L,
                        ACTOR
                );

        long original =
                aggregator.countVisitorSessions(logs);

        long incremental =
                count(counter, logs);

        assertEquals(expected, original);
        assertEquals(expected, incremental);
        assertEquals(original, incremental);
    }

    private AnalyticsLog boothLog(
            long id,
            long offsetMillis) {

        return createLog(
                id,
                offsetMillis,
                AnalyticsActionType.BOOTH_VIEW,
                1L,
                null
        );
    }

    private AnalyticsLog createLog(
            long id,
            long offsetMillis,
            AnalyticsActionType actionType,
            Long boothId,
            String targetKey) {

        AnalyticsLog log = new AnalyticsLog();

        log.setId(id);
        log.setEventId(1L);
        log.setBoothId(boothId);
        log.setActorKey(ACTOR);
        log.setActionType(actionType);
        log.setTargetKey(targetKey);

        ReflectionTestUtils.setField(
                log,
                "createdAt",
                BASE_TIME.plusNanos(
                        offsetMillis * 1_000_000
                )
        );

        return log;
    }

    // 11. 상태 복원 이후에도 기존 집계 결과와 일치
    @Test
    void restoredCounterShouldMatchOriginalAggregator() {

        IncrementalVisitorSessionCounter counter =
                new IncrementalVisitorSessionCounter(
                        IncrementalVisitorSessionCounter.Scope.EVENT,
                        1L,
                        ACTOR
                );

        List<AnalyticsLog> firstBatch = List.of(
                createLog(
                        1, 0,
                        AnalyticsActionType.BOOTH_VIEW,
                        1L, null
                ),
                createLog(
                        2, 1_000,
                        AnalyticsActionType.BOOTH_VIEW,
                        2L, null
                )
        );

        long firstDelta = count(counter, firstBatch);

        // 기존 집계 상태 저장
        IncrementalVisitorSessionCounter.Snapshot snapshot =
                counter.snapshot();

        // 새로운 객체에서 기존 상태 복원
        IncrementalVisitorSessionCounter restored =
                IncrementalVisitorSessionCounter.restore(snapshot);

        List<AnalyticsLog> secondBatch = List.of(
                createLog(
                        3, 10_000,
                        AnalyticsActionType.BOOTH_VIEW,
                        1L, null
                ),
                createLog(
                        4, 1_801_000,
                        AnalyticsActionType.BOOTH_VIEW,
                        2L, null
                )
        );

        long secondDelta = count(restored, secondBatch);

        List<AnalyticsLog> allLogs =
                new ArrayList<>(firstBatch);

        allLogs.addAll(secondBatch);

        assertEquals(1L, firstDelta);
        assertEquals(1L, secondDelta);

        assertEquals(
                aggregator.countVisitorSessions(allLogs),
                firstDelta + secondDelta
        );
    }

    // 12. Snapshot이 원본 변경에 영향을 받지 않고
    // 마지막 처리 순서까지 복원하는지 검증
    @Test
    void snapshotShouldBeIndependentAndPreserveOrder() {

        IncrementalVisitorSessionCounter counter =
                newBoothCounter();

        counter.accept(boothLog(1, 0));
        counter.accept(boothLog(2, 10_000));

        IncrementalVisitorSessionCounter.Snapshot snapshot =
                counter.snapshot();

        // Snapshot 추출 이후 원본 상태 변경
        counter.accept(boothLog(3, 15_000));

        // 기존 Snapshot은 변경되지 않아야 함
        assertEquals(BASE_TIME, snapshot.lastAccepted());

        assertEquals(
                BASE_TIME.plusSeconds(15),
                counter.snapshot().lastAccepted()
        );

        IncrementalVisitorSessionCounter restored =
                IncrementalVisitorSessionCounter.restore(snapshot);

        assertEquals(snapshot, restored.snapshot());

        // 마지막 처리 시각보다 과거의 로그는 거부
        assertThrows(
                IllegalArgumentException.class,
                () -> restored.accept(boothLog(4, 5_000))
        );

        // 정상적인 신규 로그 처리
        assertEquals(
                0,
                restored.accept(boothLog(3, 15_000))
        );

        assertEquals(
                BASE_TIME.plusSeconds(15),
                restored.snapshot().lastAccepted()
        );
    }
}