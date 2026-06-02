package CS.back.domain.analytics.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.dashboard.dto.DashboardTrendPointDto;
import CS.back.global.util.AnalyticsDateTimeSupport;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;

@UtilityClass
class AdminAnalyticsOverviewSupport {

    static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("MM/dd");

    static final List<String> VIEW_ACTION_NAMES =
            List.of("EVENT_VIEW", "BOOTH_VIEW", "BOARD_VIEW");

    static final List<String> ENGAGEMENT_ACTION_NAMES =
            List.of(
                    "BOOTH_LIKE",
                    "EVENT_LIKE",
                    "COMMENT",
                    "EXTERNAL_LINK_CLICK",
                    "SHARE");

    static final List<String> BOOTH_OPERATION_ACTION_NAMES =
            List.of("BOOTH_CLAIM", "BOOTH_CO_OWNER_ADDED", "BOOTH_UPDATE", "BOOTH_DELETE");

    static final List<String> MEMBER_ACTION_NAMES =
            List.of("MEMBER_LOGIN", "MEMBER_LOGOUT", "MEMBER_SIGNUP");

    static String actionTypeParam(AnalyticsActionType actionType) {
        return actionType == null ? null : actionType.name();
    }

    /** 조회 세션 집계용 — 필터가 비조회면 빈 목록(조회 KPI 0). */
    static List<AnalyticsActionType> viewActionTypesForQuery(AnalyticsActionType actionTypeFilter) {
        if (actionTypeFilter == null) {
            return List.of(
                    AnalyticsActionType.EVENT_VIEW,
                    AnalyticsActionType.BOOTH_VIEW,
                    AnalyticsActionType.BOARD_VIEW);
        }
        if (VIEW_ACTION_NAMES.contains(actionTypeFilter.name())) {
            return List.of(actionTypeFilter);
        }
        return List.of();
    }

    static List<AnalyticsActionType> engagementActionTypesForQuery(AnalyticsActionType actionTypeFilter) {
        if (actionTypeFilter == null) {
            return List.of(
                    AnalyticsActionType.BOOTH_LIKE,
                    AnalyticsActionType.EVENT_LIKE,
                    AnalyticsActionType.COMMENT,
                    AnalyticsActionType.EXTERNAL_LINK_CLICK);
        }
        if (ENGAGEMENT_ACTION_NAMES.contains(actionTypeFilter.name())) {
            return List.of(actionTypeFilter);
        }
        return List.of();
    }

    static Map<LocalDate, Long> toCountByDay(List<AnalyticsLogRepository.AdminDayCountProjection> rows) {
        Map<LocalDate, Long> map = new HashMap<>();
        if (rows == null) {
            return map;
        }
        for (AnalyticsLogRepository.AdminDayCountProjection row : rows) {
            if (row.getDay() == null) {
                continue;
            }
            LocalDate day = row.getDay().toLocalDate();
            map.put(day, row.getCnt() == null ? 0L : row.getCnt());
        }
        return map;
    }

    static List<DashboardTrendPointDto> buildDailyTrend(Map<LocalDate, Long> countByDay, int days) {
        LocalDate today = AnalyticsDateTimeSupport.todayKst();
        List<DashboardTrendPointDto> points = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            points.add(DashboardTrendPointDto.builder()
                    .label(day.format(DAY_LABEL))
                    .value(countByDay.getOrDefault(day, 0L))
                    .build());
        }
        return points;
    }

    static Map<LocalDate, Long> countByWeekStart(Map<LocalDate, Long> countByDay) {
        Map<LocalDate, Long> countByWeekStart = new HashMap<>();
        for (Map.Entry<LocalDate, Long> entry : countByDay.entrySet()) {
            LocalDate weekStart =
                    entry.getKey().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
            countByWeekStart.put(weekStart, countByWeekStart.getOrDefault(weekStart, 0L) + entry.getValue());
        }
        return countByWeekStart;
    }

    static List<DashboardTrendPointDto> buildWeeklyTrend(Map<LocalDate, Long> countByWeekStart, int weeks) {
        LocalDate thisWeekStart = AnalyticsDateTimeSupport.kstWeekStart(AnalyticsDateTimeSupport.todayKst());
        List<DashboardTrendPointDto> points = new ArrayList<>();
        for (int i = weeks - 1; i >= 0; i--) {
            LocalDate weekStart = thisWeekStart.minusWeeks(i);
            LocalDate weekEnd = weekStart.plusDays(6);
            points.add(DashboardTrendPointDto.builder()
                    .label(weekStart.format(DAY_LABEL) + "~" + weekEnd.format(DAY_LABEL))
                    .value(countByWeekStart.getOrDefault(weekStart, 0L))
                    .build());
        }
        return points;
    }

    static long sumDailyRange(Map<LocalDate, Long> map, LocalDate today, int oldestDaysAgo, int newestDaysAgo) {
        long sum = 0L;
        for (int d = oldestDaysAgo; d >= newestDaysAgo; d--) {
            sum += map.getOrDefault(today.minusDays(d), 0L);
        }
        return sum;
    }

    static Double percentChange(long previousTotal, long currentTotal) {
        if (previousTotal == 0L && currentTotal == 0L) {
            return null;
        }
        if (previousTotal == 0L) {
            return null;
        }
        return (currentTotal - previousTotal) * 100.0 / previousTotal;
    }

    static LocalDateTime sinceDays(int days) {
        return AnalyticsDateTimeSupport.sinceKstDaysUtc(days);
    }

    static String labelForAction(String actionType) {
        if (actionType == null) {
            return "기타";
        }
        try {
            return switch (AnalyticsActionType.valueOf(actionType)) {
                case EVENT_VIEW -> "이벤트 조회";
                case BOOTH_VIEW -> "부스 조회";
                case BOARD_VIEW -> "게시글 조회";
                case BOOTH_LIKE -> "부스 좋아요";
                case EVENT_LIKE -> "이벤트 좋아요";
                case COMMENT -> "댓글";
                case EXTERNAL_LINK_CLICK -> "외부 링크";
                case SHARE -> "공유";
                case BOOTH_CLAIM -> "부스 클레임";
                case BOOTH_CO_OWNER_ADDED -> "Co-Owner";
                case BOOTH_UPDATE -> "부스 편집";
                case BOOTH_DELETE -> "부스 삭제";
                case MEMBER_LOGIN -> "로그인";
                case MEMBER_LOGOUT -> "로그아웃";
                case MEMBER_SIGNUP -> "회원가입";
                default -> actionType;
            };
        } catch (IllegalArgumentException ex) {
            return actionType;
        }
    }
}
