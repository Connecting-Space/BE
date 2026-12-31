package CS.back.domain.analytics.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.dashboard.dto.DashboardTrendPointDto;
import CS.back.global.util.AnalyticsDateTimeSupport;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 주최/부스/Admin 대시보드 공통 조회 집계.
 * <ol>
 *   <li>요청 버스트 제거 — 과거 한 클릭에 track이 4~5회 연속 들어온 raw 로그를 1건으로 축소</li>
 *   <li>30분 방문 세션 — 동일 actor의 연속 조회는 1세션</li>
 * </ol>
 */
@Component
public class AnalyticsSessionAggregator {

    public static final long VISITOR_SESSION_TIMEOUT_MINUTES = 30L;

    /**
     * 동일 actor·동일 조회 대상·짧은 시간 안의 중복 POST(과거 FE/BE 중복 전송)를 1건으로 본다.
     */
    public static final long VIEW_REQUEST_BURST_SECONDS = 15L;

    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("MM/dd");

    public long countVisitorSessions(List<AnalyticsLog> logs) {
        return countVisitorSessionsOnDeduped(dedupeViewRequestBursts(logs));
    }

    public Map<LocalDate, Long> countVisitorSessionsByDay(List<AnalyticsLog> logs) {
        Map<LocalDate, List<AnalyticsLog>> byDay = new HashMap<>();
        if (logs == null) {
            return Map.of();
        }
        for (AnalyticsLog log : logs) {
            if (log.getCreatedAt() == null) {
                continue;
            }
            LocalDate day = AnalyticsDateTimeSupport.kstDate(log.getCreatedAt());
            byDay.computeIfAbsent(day, k -> new ArrayList<>()).add(log);
        }
        Map<LocalDate, Long> sessionsByDay = new HashMap<>();
        for (Map.Entry<LocalDate, List<AnalyticsLog>> entry : byDay.entrySet()) {
            sessionsByDay.put(entry.getKey(), countVisitorSessions(entry.getValue()));
        }
        return sessionsByDay;
    }

    /**
     * 조회 로그에서 요청 버스트만 제거한 목록. 세션 집계 전 단계.
     */
    public List<AnalyticsLog> dedupeViewRequestBursts(List<AnalyticsLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return List.of();
        }
        List<AnalyticsLog> sorted = sortByCreatedAt(logs);
        Map<String, LocalDateTime> lastBurstAccepted = new HashMap<>();
        Map<String, Boolean> sameSecondTarget = new HashMap<>();
        List<AnalyticsLog> kept = new ArrayList<>();
        for (AnalyticsLog log : sorted) {
            if (log.getCreatedAt() == null) {
                continue;
            }
            if (log.getActorKey() == null || log.getActorKey().isBlank()) {
                if (!isViewAction(log.getActionType())) {
                    kept.add(log);
                    continue;
                }
                String burstKey = resolveViewBurstKey(log);
                if (burstKey == null) {
                    kept.add(log);
                    continue;
                }
                String secondKey =
                        log.getActionType().name()
                                + "|"
                                + burstKey
                                + "|"
                                + log.getCreatedAt().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
                if (lastBurstAccepted.containsKey(secondKey)) {
                    continue;
                }
                kept.add(log);
                lastBurstAccepted.put(secondKey, log.getCreatedAt());
                continue;
            }
            if (!isViewAction(log.getActionType())) {
                kept.add(log);
                continue;
            }
            String burstKey = resolveViewBurstKey(log);
            if (burstKey == null) {
                kept.add(log);
                continue;
            }
            String dedupeKey = log.getActorKey() + "|" + log.getActionType().name() + "|" + burstKey;
            LocalDateTime prev = lastBurstAccepted.get(dedupeKey);
            if (prev != null
                    && Duration.between(prev, log.getCreatedAt()).getSeconds() < VIEW_REQUEST_BURST_SECONDS) {
                continue;
            }
            String sameSecondKey =
                    log.getActorKey()
                            + "|"
                            + log.getActionType().name()
                            + "|"
                            + burstKey
                            + "|"
                            + log.getCreatedAt().truncatedTo(
                            java.time.temporal.ChronoUnit.SECONDS
                    );
            if (sameSecondTarget.containsKey(sameSecondKey)) {
                continue;
            }
            kept.add(log);
            lastBurstAccepted.put(dedupeKey, log.getCreatedAt());
            sameSecondTarget.put(sameSecondKey, Boolean.TRUE);
        }
        return kept;
    }

    public Map<LocalDate, Long> sumDailySessionsIntoWeeks(Map<LocalDate, Long> sessionsByDay) {
        Map<LocalDate, Long> byWeek = new HashMap<>();
        for (Map.Entry<LocalDate, Long> entry : sessionsByDay.entrySet()) {
            LocalDate weekStart =
                    entry.getKey().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
            byWeek.put(weekStart, byWeek.getOrDefault(weekStart, 0L) + entry.getValue());
        }
        return byWeek;
    }

    public long sumDailyRange(Map<LocalDate, Long> sessionsByDay, LocalDate today, int oldestDaysAgo, int newestDaysAgo) {
        long sum = 0L;
        for (int d = oldestDaysAgo; d >= newestDaysAgo; d--) {
            sum += sessionsByDay.getOrDefault(today.minusDays(d), 0L);
        }
        return sum;
    }

    public List<DashboardTrendPointDto> buildDailyTrend(Map<LocalDate, Long> sessionsByDay, int days) {
        LocalDate today = AnalyticsDateTimeSupport.todayKst();
        List<DashboardTrendPointDto> points = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            points.add(DashboardTrendPointDto.builder()
                    .label(day.format(DAY_LABEL))
                    .value(sessionsByDay.getOrDefault(day, 0L))
                    .build());
        }
        return points;
    }

    public List<DashboardTrendPointDto> buildWeeklyTrend(Map<LocalDate, Long> sessionsByWeekStart, int weeks) {
        LocalDate thisWeekStart = AnalyticsDateTimeSupport.kstWeekStart(AnalyticsDateTimeSupport.todayKst());
        List<DashboardTrendPointDto> points = new ArrayList<>();
        for (int i = weeks - 1; i >= 0; i--) {
            LocalDate weekStart = thisWeekStart.minusWeeks(i);
            LocalDate weekEnd = weekStart.plusDays(6);
            points.add(DashboardTrendPointDto.builder()
                    .label(weekStart.format(DAY_LABEL) + "~" + weekEnd.format(DAY_LABEL))
                    .value(sessionsByWeekStart.getOrDefault(weekStart, 0L))
                    .build());
        }
        return points;
    }

    public long countSessionsForActionType(List<AnalyticsLog> viewLogs, String actionTypeName) {
        if (viewLogs == null || actionTypeName == null) {
            return 0L;
        }
        List<AnalyticsLog> filtered = new ArrayList<>();
        for (AnalyticsLog log : viewLogs) {
            if (log.getActionType() != null && actionTypeName.equals(log.getActionType().name())) {
                filtered.add(log);
            }
        }
        return countVisitorSessions(filtered);
    }

    private long countVisitorSessionsOnDeduped(List<AnalyticsLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return 0L;
        }
        List<AnalyticsLog> sorted = sortByCreatedAt(logs);
        Map<String, LocalDateTime> lastAccepted = new HashMap<>();
        long count = 0L;
        for (AnalyticsLog log : sorted) {
            if (log.getCreatedAt() == null || log.getActorKey() == null || log.getActorKey().isBlank()) {
                continue;
            }
            String actorKey = log.getActorKey();
            LocalDateTime prev = lastAccepted.get(actorKey);
            if (prev == null
                    || Duration.between(prev, log.getCreatedAt()).toMinutes() >= VISITOR_SESSION_TIMEOUT_MINUTES) {
                count++;
            }
            lastAccepted.put(actorKey, log.getCreatedAt());
        }
        return count;
    }

    private boolean isViewAction(AnalyticsActionType actionType) {
        return actionType == AnalyticsActionType.EVENT_VIEW
                || actionType == AnalyticsActionType.BOOTH_VIEW
                || actionType == AnalyticsActionType.BOARD_VIEW;
    }

    private String resolveViewBurstKey(AnalyticsLog log) {
        AnalyticsActionType actionType = log.getActionType();
        if (actionType == AnalyticsActionType.BOOTH_VIEW) {
            return log.getBoothId() == null ? null : "booth:" + log.getBoothId();
        }
        if (actionType == AnalyticsActionType.EVENT_VIEW) {
            return log.getEventId() == null ? null : "event:" + log.getEventId();
        }
        if (actionType == AnalyticsActionType.BOARD_VIEW) {
            String tk = log.getTargetKey();
            if (tk != null && !tk.isBlank()) {
                return "board:" + tk.trim();
            }
            return null;
        }
        return null;
    }

    private List<AnalyticsLog> sortByCreatedAt(List<AnalyticsLog> logs) {
        return logs.stream()
                .sorted(
                        Comparator.comparing(AnalyticsLog::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                                .thenComparing(AnalyticsLog::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    /** 부스 ID별 BOOTH_VIEW 세션 수 — logs는 findViewLogsByBoothIdsAndActionTypeOrderByCreatedAt 결과 */
    public Map<Long, Long> countVisitorSessionsByBoothId(
            List<AnalyticsLog> logs, Collection<Long> boothIds) {
        Map<Long, List<AnalyticsLog>> byBooth = new HashMap<>();
        if (logs != null) {
            for (AnalyticsLog log : logs) {
                if (log.getBoothId() == null) {
                    continue;
                }
                byBooth.computeIfAbsent(log.getBoothId(), k -> new ArrayList<>()).add(log);
            }
        }
        Map<Long, Long> result = new HashMap<>();
        if (boothIds == null) {
            return result;
        }
        for (Long boothId : boothIds) {
            if (boothId == null) {
                continue;
            }
            result.put(boothId, countVisitorSessions(byBooth.getOrDefault(boothId, List.of())));
        }
        return result;
    }

    /** 이벤트 ID별 EVENT/BOOTH/BOARD 조회 세션 수 */
    public Map<Long, Long> countVisitorSessionsByEventId(
            List<AnalyticsLog> logs, Collection<Long> eventIds) {
        Map<Long, List<AnalyticsLog>> byEvent = new HashMap<>();
        if (logs != null) {
            for (AnalyticsLog log : logs) {
                if (log.getEventId() == null) {
                    continue;
                }
                byEvent.computeIfAbsent(log.getEventId(), k -> new ArrayList<>()).add(log);
            }
        }
        Map<Long, Long> result = new HashMap<>();
        if (eventIds == null) {
            return result;
        }
        for (Long eventId : eventIds) {
            if (eventId == null) {
                continue;
            }
            result.put(eventId, countVisitorSessions(byEvent.getOrDefault(eventId, List.of())));
        }
        return result;
    }
}
