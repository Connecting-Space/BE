package CS.back.domain.dashboard.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.boothLike.repository.BoothLikeRepository;
import CS.back.domain.comment.entity.Comment;
import CS.back.domain.comment.repository.CommentRepository;
import CS.back.domain.dashboard.dto.BoothOperatorDashboardResponseDto;
import CS.back.domain.dashboard.dto.DashboardTrendPointDto;
import CS.back.domain.dashboard.dto.OrganizerDashboardResponseDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.global.entity.TargetType;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {
    private static final DateTimeFormatter DAY_LABEL_FORMATTER = DateTimeFormatter.ofPattern("MM/dd");
    private static final long VISITOR_SESSION_TIMEOUT_MINUTES = 30L;

    private static final List<AnalyticsActionType> VIEW_ACTIONS =
            List.of(AnalyticsActionType.EVENT_VIEW, AnalyticsActionType.BOOTH_VIEW);
    private static final List<AnalyticsActionType> VIEW_ACTIONS_WITH_NOTICE =
            List.of(AnalyticsActionType.EVENT_VIEW, AnalyticsActionType.BOOTH_VIEW, AnalyticsActionType.BOARD_VIEW);
    private static final List<AnalyticsActionType> EVENT_INTERACTION_ACTIONS =
            List.of(
                    AnalyticsActionType.BOOTH_LIKE,
                    AnalyticsActionType.EVENT_LIKE,
                    AnalyticsActionType.COMMENT,
                    AnalyticsActionType.SHARE,
                    AnalyticsActionType.BOOTH_CLICK,
                    AnalyticsActionType.IMAGE_CLICK,
                    AnalyticsActionType.EXTERNAL_LINK_CLICK);
    private static final List<AnalyticsActionType> BOOTH_INTERACTION_ACTIONS =
            List.of(
                    AnalyticsActionType.BOOTH_LIKE,
                    AnalyticsActionType.COMMENT,
                    AnalyticsActionType.SHARE,
                    AnalyticsActionType.BOOTH_CLICK,
                    AnalyticsActionType.IMAGE_CLICK,
                    AnalyticsActionType.EXTERNAL_LINK_CLICK);

    private final AnalyticsLogRepository analyticsLogRepository;
    private final EventRepository eventRepository;
    private final BoothRepository boothRepository;
    private final BoothLikeRepository boothLikeRepository;
    private final CommentRepository commentRepository;

    @Override
    public long countCooldownAppliedEventViews(Long eventId) {
        if (!eventRepository.existsById(eventId)) {
            return 0L;
        }
        return countEventSessionViews(eventId);
    }

    @Override
    public long countCooldownAppliedBoothViews(Long boothId) {
        if (!boothRepository.existsById(boothId)) {
            return 0L;
        }
        List<AnalyticsLog> logs =
                analyticsLogRepository.findViewLogsByBoothAndActionTypeOrderByCreatedAt(
                        boothId, AnalyticsActionType.BOOTH_VIEW);
        return countVisitorSessions(logs);
    }

    @Override
    public OrganizerDashboardResponseDto getOrganizerDashboard(Long eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId);
        }

        long totalParticipantUsers =
                analyticsLogRepository.countDistinctActorsByEventAndActionTypes(eventId, VIEW_ACTIONS_WITH_NOTICE);
        long cooldownTotalVisitors = countEventSessionViews(eventId);
        long totalInteractions =
                analyticsLogRepository.countByEventAndActionTypes(eventId, EVENT_INTERACTION_ACTIONS);

        List<AnalyticsLogRepository.BoothMetricProjection> topViewRows =
                analyticsLogRepository.findTopBoothsByEventAndActionTypes(
                        eventId, List.of(AnalyticsActionType.BOOTH_VIEW), PageRequest.of(0, 5));
        List<AnalyticsLogRepository.BoothMetricProjection> topInteractionRows =
                analyticsLogRepository.findTopBoothsByEventAndActionTypes(
                        eventId, BOOTH_INTERACTION_ACTIONS, PageRequest.of(0, 5));

        List<Long> boothIds = topViewRows.stream().map(AnalyticsLogRepository.BoothMetricProjection::getBoothId).toList();
        List<Long> boothIds2 = topInteractionRows.stream().map(AnalyticsLogRepository.BoothMetricProjection::getBoothId).toList();
        Map<Long, Booth> boothMap = boothRepository.findAllById(concatDistinct(boothIds, boothIds2)).stream()
                .collect(Collectors.toMap(Booth::getId, Function.identity()));

        List<OrganizerDashboardResponseDto.BoothMetricDto> topViewedBooths =
                topViewRows.stream()
                        .map(
                                row -> OrganizerDashboardResponseDto.BoothMetricDto.builder()
                                        .boothId(row.getBoothId())
                                        .boothName(resolveBoothName(boothMap, row.getBoothId()))
                                        .value(row.getValue() == null ? 0L : row.getValue())
                                        .build())
                        .toList();

        List<OrganizerDashboardResponseDto.BoothMetricDto> topInteractedBooths =
                topInteractionRows.stream()
                        .map(
                                row -> OrganizerDashboardResponseDto.BoothMetricDto.builder()
                                        .boothId(row.getBoothId())
                                        .boothName(resolveBoothName(boothMap, row.getBoothId()))
                                        .value(row.getValue() == null ? 0L : row.getValue())
                                        .build())
                        .toList();

        List<OrganizerDashboardResponseDto.CategoryMetricDto> topCategoriesByViews =
                analyticsLogRepository
                        .findTopCategoriesByEventAndActionTypes(
                                eventId, List.of(AnalyticsActionType.BOOTH_VIEW), PageRequest.of(0, 5))
                        .stream()
                        .map(
                                row -> OrganizerDashboardResponseDto.CategoryMetricDto.builder()
                                        .category(row.getCategory())
                                        .value(row.getValue() == null ? 0L : row.getValue())
                                        .build())
                        .toList();

        List<OrganizerDashboardResponseDto.CategoryMetricDto> topCategoriesByInteractions =
                analyticsLogRepository
                        .findTopCategoriesByEventAndActionTypes(
                                eventId, BOOTH_INTERACTION_ACTIONS, PageRequest.of(0, 5))
                        .stream()
                        .map(
                                row -> OrganizerDashboardResponseDto.CategoryMetricDto.builder()
                                        .category(row.getCategory())
                                        .value(row.getValue() == null ? 0L : row.getValue())
                                        .build())
                        .toList();

        List<AnalyticsLog> eventViewLogs = analyticsLogRepository.findLogsByEventAndActionTypesOrderByCreatedAt(
                eventId, VIEW_ACTIONS_WITH_NOTICE);
        List<AnalyticsLog> eventInteractionLogs = analyticsLogRepository.findLogsByEventAndActionTypesOrderByCreatedAt(
                eventId, EVENT_INTERACTION_ACTIONS);
        Map<LocalDate, Long> eventSessionsByDay = countVisitorSessionsByDay(eventViewLogs);
        List<DashboardTrendPointDto> orgDailyViewTrend = buildDailyTrend(eventSessionsByDay, 7);
        List<DashboardTrendPointDto> orgDailyViewTrend30 = buildDailyTrend(eventSessionsByDay, 30);
        List<DashboardTrendPointDto> orgWeeklyViewTrend =
                buildWeeklyTrend(sumDailyMapIntoWeeks(eventSessionsByDay), 4);
        List<DashboardTrendPointDto> orgDailyInteractionTrend = buildDailyTrend(eventInteractionLogs, 7);
        List<DashboardTrendPointDto> orgDailyInteractionTrend30 = buildDailyTrend(eventInteractionLogs, 30);
        List<DashboardTrendPointDto> orgWeeklyInteractionTrend = buildWeeklyTrend(eventInteractionLogs, 4);

        Map<LocalDate, Long> eventViewByDay = eventSessionsByDay;
        Map<LocalDate, Long> eventIxByDay = countByDay(eventInteractionLogs);
        LocalDate today = LocalDate.now();
        LocalDate thisWeekStart = today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
        Map<LocalDate, Long> eventViewByWeek = sumDailyMapIntoWeeks(eventSessionsByDay);
        Map<LocalDate, Long> eventIxByWeek = countByWeekStart(eventInteractionLogs);

        long evCur7 = sumDailyRange(eventViewByDay, today, 6, 0);
        long evPrev7 = sumDailyRange(eventViewByDay, today, 13, 7);
        long eiCur7 = sumDailyRange(eventIxByDay, today, 6, 0);
        long eiPrev7 = sumDailyRange(eventIxByDay, today, 13, 7);
        long evCur30 = sumDailyRange(eventViewByDay, today, 29, 0);
        long evPrev30 = sumDailyRange(eventViewByDay, today, 59, 30);
        long eiCur30 = sumDailyRange(eventIxByDay, today, 29, 0);
        long eiPrev30 = sumDailyRange(eventIxByDay, today, 59, 30);
        LocalDate orgOldest4w = thisWeekStart.minusWeeks(3);
        long evCur4w = sumWeeklyWindow(eventViewByWeek, orgOldest4w, 4);
        long evPrev4w = sumWeeklyWindow(eventViewByWeek, orgOldest4w.minusWeeks(4), 4);
        long eiCur4w = sumWeeklyWindow(eventIxByWeek, orgOldest4w, 4);
        long eiPrev4w = sumWeeklyWindow(eventIxByWeek, orgOldest4w.minusWeeks(4), 4);

        long orgUnique7d = countDistinctActorsInDailyRange(eventViewLogs, today, 6, 0);
        long orgUnique30d = countDistinctActorsInDailyRange(eventViewLogs, today, 29, 0);
        long orgUnique4w = countDistinctActorsInWeeklyRange(eventViewLogs, orgOldest4w, 4);

        return OrganizerDashboardResponseDto.builder()
                .uniqueVisitors(totalParticipantUsers)
                .cooldownTotalVisitors(cooldownTotalVisitors)
                .totalParticipantUsers(totalParticipantUsers)
                .totalContentViews(cooldownTotalVisitors)
                .totalInteractions(totalInteractions)
                .topViewedBooths(topViewedBooths)
                .topInteractedBooths(topInteractedBooths)
                .topCategoriesByViews(topCategoriesByViews)
                .topCategoriesByInteractions(topCategoriesByInteractions)
                .dailyViewTrend(orgDailyViewTrend)
                .dailyViewTrend30(orgDailyViewTrend30)
                .weeklyViewTrend(orgWeeklyViewTrend)
                .dailyInteractionTrend(orgDailyInteractionTrend)
                .dailyInteractionTrend30(orgDailyInteractionTrend30)
                .weeklyInteractionTrend(orgWeeklyInteractionTrend)
                .viewTrendChangePct7d(percentChange(evPrev7, evCur7))
                .interactionTrendChangePct7d(percentChange(eiPrev7, eiCur7))
                .viewTrendChangePct30d(percentChange(evPrev30, evCur30))
                .interactionTrendChangePct30d(percentChange(eiPrev30, eiCur30))
                .viewTrendChangePct4w(percentChange(evPrev4w, evCur4w))
                .interactionTrendChangePct4w(percentChange(eiPrev4w, eiCur4w))
                .sessionVisitors7d(evCur7)
                .sessionVisitors30d(evCur30)
                .sessionVisitors4w(evCur4w)
                .uniqueVisitors7d(orgUnique7d)
                .uniqueVisitors30d(orgUnique30d)
                .uniqueVisitors4w(orgUnique4w)
                .build();
    }

    @Override
    public BoothOperatorDashboardResponseDto getBoothOperatorDashboard(Long boothId) {
        if (!boothRepository.existsById(boothId)) {
            throw new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId);
        }
        long uniqueViewUsers = analyticsLogRepository.countDistinctActorsByBoothAndActionType(
                boothId, AnalyticsActionType.BOOTH_VIEW);
        List<AnalyticsLog> boothViewLogs =
                analyticsLogRepository.findViewLogsByBoothAndActionTypeOrderByCreatedAt(
                        boothId, AnalyticsActionType.BOOTH_VIEW);
        long cooldownTotalViewUsers = countVisitorSessions(boothViewLogs);
        long totalInteractions = countBoothLikeAndCommentInteractions(boothId);
        long imageClickOrExpandCount = analyticsLogRepository.countByBoothAndActionTypes(
                boothId, List.of(AnalyticsActionType.IMAGE_CLICK));
        List<AnalyticsLog> linkLogs = analyticsLogRepository.findLogsByBoothAndActionTypesOrderByCreatedAt(
                boothId, List.of(AnalyticsActionType.EXTERNAL_LINK_CLICK));
        long externalLinkClickCount = countCooldown(linkLogs);
        Map<String, List<AnalyticsLog>> linkLogsByTarget = new LinkedHashMap<>();
        for (AnalyticsLog log : linkLogs) {
            String tk = log.getTargetKey();
            if (tk == null || tk.isBlank()) {
                tk = "";
            }
            linkLogsByTarget.computeIfAbsent(tk, k -> new ArrayList<>()).add(log);
        }
        List<BoothOperatorDashboardResponseDto.LinkClickMetricDto> linkClickMetrics =
                linkLogsByTarget.entrySet().stream()
                        .filter(e -> !e.getKey().isBlank())
                        .map(
                                e -> BoothOperatorDashboardResponseDto.LinkClickMetricDto.builder()
                                        .targetKey(e.getKey())
                                        .value(countCooldown(e.getValue()))
                                        .build())
                        .sorted(Comparator.comparingLong(
                                        BoothOperatorDashboardResponseDto.LinkClickMetricDto::getValue)
                                .reversed())
                        .toList();
        Map<LocalDate, Long> visitorSessionsByDay = countVisitorSessionsByDay(boothViewLogs);
        List<DashboardTrendPointDto> dailyViewTrend = buildDailyTrend(visitorSessionsByDay, 7);
        List<DashboardTrendPointDto> dailyViewTrend30 = buildDailyTrend(visitorSessionsByDay, 30);
        List<DashboardTrendPointDto> weeklyViewTrend =
                buildWeeklyTrend(sumDailyMapIntoWeeks(visitorSessionsByDay), 4);
        Map<LocalDate, Long> interactionByDay = countBoothInteractionByDay(boothId);
        Map<LocalDate, Long> interactionByWeek = countBoothInteractionByWeekStart(boothId);
        List<DashboardTrendPointDto> dailyInteractionTrend = buildDailyTrend(interactionByDay, 7);
        List<DashboardTrendPointDto> dailyInteractionTrend30 = buildDailyTrend(interactionByDay, 30);
        List<DashboardTrendPointDto> weeklyInteractionTrend = buildWeeklyTrend(interactionByWeek, 4);

        LocalDate today = LocalDate.now();
        LocalDate thisWeekStart = today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
        Map<LocalDate, Long> viewByWeek = sumDailyMapIntoWeeks(visitorSessionsByDay);

        long cur7v = sumDailyRange(visitorSessionsByDay, today, 6, 0);
        long prev7v = sumDailyRange(visitorSessionsByDay, today, 13, 7);
        long cur7i = sumDailyRange(interactionByDay, today, 6, 0);
        long prev7i = sumDailyRange(interactionByDay, today, 13, 7);

        long cur30v = sumDailyRange(visitorSessionsByDay, today, 29, 0);
        long prev30v = sumDailyRange(visitorSessionsByDay, today, 59, 30);
        long cur30i = sumDailyRange(interactionByDay, today, 29, 0);
        long prev30i = sumDailyRange(interactionByDay, today, 59, 30);

        LocalDate oldest4w = thisWeekStart.minusWeeks(3);
        long cur4wv = sumWeeklyWindow(viewByWeek, oldest4w, 4);
        long prev4wv = sumWeeklyWindow(viewByWeek, oldest4w.minusWeeks(4), 4);
        long cur4wi = sumWeeklyWindow(interactionByWeek, oldest4w, 4);
        long prev4wi = sumWeeklyWindow(interactionByWeek, oldest4w.minusWeeks(4), 4);

        long boothUnique7d = countDistinctActorsInDailyRange(boothViewLogs, today, 6, 0);
        long boothUnique30d = countDistinctActorsInDailyRange(boothViewLogs, today, 29, 0);
        long boothUnique4w = countDistinctActorsInWeeklyRange(boothViewLogs, oldest4w, 4);

        return BoothOperatorDashboardResponseDto.builder()
                .engagementsByEvent(buildEngagementsByEvent(boothId))
                .boothId(boothId)
                .uniqueViewUsers(uniqueViewUsers)
                .cooldownTotalViewUsers(cooldownTotalViewUsers)
                .totalViews(cooldownTotalViewUsers)
                .totalInteractions(totalInteractions)
                .imageClickOrExpandCount(imageClickOrExpandCount)
                .externalLinkClickCount(externalLinkClickCount)
                .linkClickMetrics(linkClickMetrics)
                .dailyViewTrend(dailyViewTrend)
                .dailyViewTrend30(dailyViewTrend30)
                .weeklyViewTrend(weeklyViewTrend)
                .dailyInteractionTrend(dailyInteractionTrend)
                .dailyInteractionTrend30(dailyInteractionTrend30)
                .weeklyInteractionTrend(weeklyInteractionTrend)
                .viewTrendChangePct7d(percentChange(prev7v, cur7v))
                .interactionTrendChangePct7d(percentChange(prev7i, cur7i))
                .viewTrendChangePct30d(percentChange(prev30v, cur30v))
                .interactionTrendChangePct30d(percentChange(prev30i, cur30i))
                .viewTrendChangePct4w(percentChange(prev4wv, cur4wv))
                .interactionTrendChangePct4w(percentChange(prev4wi, cur4wi))
                .sessionVisitors7d(cur7v)
                .sessionVisitors30d(cur30v)
                .sessionVisitors4w(cur4wv)
                .uniqueVisitors7d(boothUnique7d)
                .uniqueVisitors30d(boothUnique30d)
                .uniqueVisitors4w(boothUnique4w)
                .build();
    }

    /** 부스 대시보드 상호작용 = booth_like + 삭제 반영된 부스 댓글 (링크·클릭·공유 로그 제외) */
    private long countBoothLikeAndCommentInteractions(Long boothId) {
        return boothLikeRepository.countByBoothId(boothId)
                + commentRepository.countByTargetTypeAndTargetIdAndDeletedAtIsNull(TargetType.BOOTH, boothId);
    }

    private Map<LocalDate, Long> countBoothInteractionByDay(Long boothId) {
        Map<LocalDate, Long> countByDay = new HashMap<>();
        mergeCreatedAtIntoDayMap(countByDay, boothLikeRepository.findCreatedAtByBoothId(boothId));
        mergeCreatedAtIntoDayMap(
                countByDay, commentRepository.findCreatedAtByActiveBoothComments(TargetType.BOOTH, boothId));
        return countByDay;
    }

    private Map<LocalDate, Long> countBoothInteractionByWeekStart(Long boothId) {
        Map<LocalDate, Long> countByWeekStart = new HashMap<>();
        mergeCreatedAtIntoWeekMap(countByWeekStart, boothLikeRepository.findCreatedAtByBoothId(boothId));
        mergeCreatedAtIntoWeekMap(
                countByWeekStart, commentRepository.findCreatedAtByActiveBoothComments(TargetType.BOOTH, boothId));
        return countByWeekStart;
    }

    private void mergeCreatedAtIntoDayMap(Map<LocalDate, Long> countByDay, List<LocalDateTime> timestamps) {
        if (timestamps == null) {
            return;
        }
        for (LocalDateTime ts : timestamps) {
            if (ts == null) {
                continue;
            }
            LocalDate day = ts.toLocalDate();
            countByDay.put(day, countByDay.getOrDefault(day, 0L) + 1L);
        }
    }

    private void mergeCreatedAtIntoWeekMap(Map<LocalDate, Long> countByWeekStart, List<LocalDateTime> timestamps) {
        if (timestamps == null) {
            return;
        }
        for (LocalDateTime ts : timestamps) {
            if (ts == null) {
                continue;
            }
            LocalDate weekStart =
                    ts.toLocalDate().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
            countByWeekStart.put(weekStart, countByWeekStart.getOrDefault(weekStart, 0L) + 1L);
        }
    }

    private List<DashboardTrendPointDto> buildDailyTrend(Map<LocalDate, Long> countByDay, int days) {
        LocalDate today = LocalDate.now();
        List<DashboardTrendPointDto> points = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            points.add(DashboardTrendPointDto.builder()
                    .label(day.format(DAY_LABEL_FORMATTER))
                    .value(countByDay.getOrDefault(day, 0L))
                    .build());
        }
        return points;
    }

    private List<DashboardTrendPointDto> buildWeeklyTrend(Map<LocalDate, Long> countByWeekStart, int weeks) {
        LocalDate thisWeekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
        List<DashboardTrendPointDto> points = new ArrayList<>();
        for (int i = weeks - 1; i >= 0; i--) {
            LocalDate weekStart = thisWeekStart.minusWeeks(i);
            LocalDate weekEnd = weekStart.plusDays(6);
            points.add(DashboardTrendPointDto.builder()
                    .label(weekStart.format(DAY_LABEL_FORMATTER) + "~" + weekEnd.format(DAY_LABEL_FORMATTER))
                    .value(countByWeekStart.getOrDefault(weekStart, 0L))
                    .build());
        }
        return points;
    }

    private Map<LocalDate, Long> countByDay(List<AnalyticsLog> logs) {
        Map<LocalDate, Long> countByDay = new HashMap<>();
        for (AnalyticsLog log : logs) {
            if (log.getCreatedAt() == null) {
                continue;
            }
            LocalDate day = log.getCreatedAt().toLocalDate();
            countByDay.put(day, countByDay.getOrDefault(day, 0L) + 1L);
        }
        return countByDay;
    }

    private Map<LocalDate, Long> countByWeekStart(List<AnalyticsLog> logs) {
        Map<LocalDate, Long> countByWeekStart = new HashMap<>();
        for (AnalyticsLog log : logs) {
            if (log.getCreatedAt() == null) {
                continue;
            }
            LocalDate weekStart = log.getCreatedAt()
                    .toLocalDate()
                    .with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
            countByWeekStart.put(weekStart, countByWeekStart.getOrDefault(weekStart, 0L) + 1L);
        }
        return countByWeekStart;
    }

    /** daysAgo oldest .. daysAgo newest (inclusive), e.g. 6..0 = last 7 days */
    private long sumDailyRange(Map<LocalDate, Long> map, LocalDate today, int oldestDaysAgo, int newestDaysAgo) {
        long s = 0L;
        for (int d = oldestDaysAgo; d >= newestDaysAgo; d--) {
            LocalDate day = today.minusDays(d);
            s += map.getOrDefault(day, 0L);
        }
        return s;
    }

    private long sumWeeklyWindow(Map<LocalDate, Long> countByWeekStart, LocalDate oldestWeekStart, int numWeeks) {
        long s = 0L;
        for (int i = 0; i < numWeeks; i++) {
            LocalDate ws = oldestWeekStart.plusWeeks(i);
            s += countByWeekStart.getOrDefault(ws, 0L);
        }
        return s;
    }

    private Double percentChange(long previousTotal, long currentTotal) {
        if (previousTotal == 0L && currentTotal == 0L) {
            return null;
        }
        if (previousTotal == 0L) {
            return null;
        }
        return (currentTotal - previousTotal) * 100.0 / previousTotal;
    }

    private List<DashboardTrendPointDto> buildDailyTrend(List<AnalyticsLog> logs, int days) {
        return buildDailyTrend(countByDay(logs), days);
    }

    private List<DashboardTrendPointDto> buildWeeklyTrend(List<AnalyticsLog> logs, int weeks) {
        return buildWeeklyTrend(countByWeekStart(logs), weeks);
    }

    private String resolveBoothName(Map<Long, Booth> boothMap, Long boothId) {
        Booth booth = boothMap.get(boothId);
        return booth == null ? null : booth.getName();
    }

    private List<Long> concatDistinct(List<Long> first, List<Long> second) {
        return java.util.stream.Stream.concat(first.stream(), second.stream()).distinct().toList();
    }

    private long countEventSessionViews(Long eventId) {
        List<CS.back.domain.analytics.entity.AnalyticsLog> logs =
                analyticsLogRepository.findViewLogsByEventAndActionTypesOrderByCreatedAt(eventId, VIEW_ACTIONS_WITH_NOTICE);
        return countVisitorSessions(logs);
    }

    /**
     * 일별 방문 세션 수 — 상단 「총 방문자 수」와 동일 규칙(30분)을 날짜별로 적용.
     */
    private long countDistinctActorsInDailyRange(
            List<AnalyticsLog> logs, LocalDate today, int oldestDaysAgo, int newestDaysAgo) {
        LocalDate from = today.minusDays(oldestDaysAgo);
        LocalDate to = today.minusDays(newestDaysAgo);
        return logs.stream()
                .filter(log -> log.getCreatedAt() != null)
                .filter(log -> log.getActorKey() != null && !log.getActorKey().isBlank())
                .filter(log -> {
                    LocalDate day = log.getCreatedAt().toLocalDate();
                    return !day.isBefore(from) && !day.isAfter(to);
                })
                .map(AnalyticsLog::getActorKey)
                .distinct()
                .count();
    }

    private long countDistinctActorsInWeeklyRange(
            List<AnalyticsLog> logs, LocalDate oldestWeekStart, int numWeeks) {
        LocalDate from = oldestWeekStart;
        LocalDate to = oldestWeekStart.plusWeeks(numWeeks).minusDays(1);
        return logs.stream()
                .filter(log -> log.getCreatedAt() != null)
                .filter(log -> log.getActorKey() != null && !log.getActorKey().isBlank())
                .filter(log -> {
                    LocalDate day = log.getCreatedAt().toLocalDate();
                    return !day.isBefore(from) && !day.isAfter(to);
                })
                .map(AnalyticsLog::getActorKey)
                .distinct()
                .count();
    }

    private Map<LocalDate, Long> countVisitorSessionsByDay(List<AnalyticsLog> logs) {
        Map<LocalDate, List<AnalyticsLog>> byDay = new HashMap<>();
        for (AnalyticsLog log : logs) {
            if (log.getCreatedAt() == null) {
                continue;
            }
            LocalDate day = log.getCreatedAt().toLocalDate();
            byDay.computeIfAbsent(day, k -> new ArrayList<>()).add(log);
        }
        Map<LocalDate, Long> sessionsByDay = new HashMap<>();
        for (Map.Entry<LocalDate, List<AnalyticsLog>> entry : byDay.entrySet()) {
            List<AnalyticsLog> dayLogs = entry.getValue();
            dayLogs.sort(
                    Comparator.comparing(AnalyticsLog::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(AnalyticsLog::getId, Comparator.nullsLast(Comparator.naturalOrder())));
            sessionsByDay.put(entry.getKey(), countVisitorSessions(dayLogs));
        }
        return sessionsByDay;
    }

    private Map<LocalDate, Long> sumDailyMapIntoWeeks(Map<LocalDate, Long> daily) {
        Map<LocalDate, Long> byWeek = new HashMap<>();
        for (Map.Entry<LocalDate, Long> entry : daily.entrySet()) {
            LocalDate weekStart =
                    entry.getKey().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
            byWeek.put(weekStart, byWeek.getOrDefault(weekStart, 0L) + entry.getValue());
        }
        return byWeek;
    }

    /**
     * 동일 actor의 마지막 활동 기준으로 세션 타임아웃(30분)을 넘기면 새 방문으로 집계한다.
     * 이벤트/부스/게시글 내부 이동은 같은 세션 내에서는 1회로 유지된다.
     */
    private long countVisitorSessions(List<CS.back.domain.analytics.entity.AnalyticsLog> logs) {
        Map<String, LocalDateTime> lastAccepted = new HashMap<>();
        long count = 0L;
        for (CS.back.domain.analytics.entity.AnalyticsLog log : logs) {
            if (log.getCreatedAt() == null || log.getActorKey() == null || log.getActorKey().isBlank()) {
                continue;
            }
            String actorKey = log.getActorKey();
            LocalDateTime prev = lastAccepted.get(actorKey);
            if (prev == null
                    || Duration.between(prev, log.getCreatedAt()).toMinutes() >= VISITOR_SESSION_TIMEOUT_MINUTES) {
                count++;
                lastAccepted.put(actorKey, log.getCreatedAt());
                continue;
            }
            lastAccepted.put(actorKey, log.getCreatedAt());
        }
        return count;
    }

    /**
     * 기존 액션+타깃 기반 쿨다운 집계(링크 클릭 등 행동 지표용).
     * 방문자 수는 countVisitorSessions를 사용한다.
     */
    private long countCooldown(List<CS.back.domain.analytics.entity.AnalyticsLog> logs) {
        Map<String, LocalDateTime> lastAccepted = new HashMap<>();
        long count = 0L;
        for (CS.back.domain.analytics.entity.AnalyticsLog log : logs) {
            if (log.getCreatedAt() == null || log.getActorKey() == null || log.getActorKey().isBlank()) {
                continue;
            }
            String targetKey = resolveCooldownTargetKey(log);
            if (targetKey == null) {
                continue;
            }
            long cooldownMinutes = resolveCooldownMinutes(log.getActionType());
            String key = log.getActorKey() + "|" + log.getActionType().name() + "|" + targetKey;
            LocalDateTime prev = lastAccepted.get(key);
            if (prev == null || Duration.between(prev, log.getCreatedAt()).toMinutes() >= cooldownMinutes) {
                count++;
                lastAccepted.put(key, log.getCreatedAt());
                continue;
            }
            lastAccepted.put(key, log.getCreatedAt());
        }
        return count;
    }

    private long resolveCooldownMinutes(AnalyticsActionType actionType) {
        if (actionType == AnalyticsActionType.BOOTH_VIEW
                || actionType == AnalyticsActionType.EXTERNAL_LINK_CLICK) {
            return 3L;
        }
        if (actionType == AnalyticsActionType.EVENT_VIEW || actionType == AnalyticsActionType.BOARD_VIEW) {
            return 5L;
        }
        return 5L;
    }

    private String resolveCooldownTargetKey(CS.back.domain.analytics.entity.AnalyticsLog log) {
        if (log.getActionType() == AnalyticsActionType.BOOTH_VIEW) {
            return log.getBoothId() == null ? null : "booth:" + log.getBoothId();
        }
        if (log.getActionType() == AnalyticsActionType.EXTERNAL_LINK_CLICK) {
            String tk = log.getTargetKey();
            if (tk != null && !tk.isBlank()) {
                return "link:" + tk;
            }
            return log.getBoothId() == null ? null : "booth:" + log.getBoothId() + ":link";
        }
        if (log.getActionType() == AnalyticsActionType.EVENT_VIEW) {
            return log.getEventId() == null ? null : "event:" + log.getEventId();
        }
        if (log.getActionType() == AnalyticsActionType.BOARD_VIEW) {
            if (log.getTargetKey() != null && !log.getTargetKey().isBlank()) {
                return "board:" + log.getTargetKey();
            }
            return null;
        }
        return null;
    }

    private List<BoothOperatorDashboardResponseDto.EventEngagementDto> buildEngagementsByEvent(Long boothId) {
        Map<Long, Long> likesByEvent = new HashMap<>();
        for (BoothLikeRepository.EventLikeCountProjection row :
                boothLikeRepository.countByBoothIdGroupByEventId(boothId)) {
            likesByEvent.put(row.getEventId(), row.getCnt() == null ? 0L : row.getCnt());
        }
        Map<Long, Long> commentsByEvent = new HashMap<>();
        for (CommentRepository.EventCommentCountProjection row :
                commentRepository.countBoothCommentsGroupByEventId(TargetType.BOOTH, boothId)) {
            commentsByEvent.put(row.getEventId(), row.getCnt() == null ? 0L : row.getCnt());
        }

        LinkedHashSet<Long> nonNullEventOrder = new LinkedHashSet<>();
        for (Long eid : boothRepository.findLinkedEventIdsByBoothId(boothId)) {
            if (eid != null) {
                nonNullEventOrder.add(eid);
            }
        }
        for (Long eid : commentRepository.findDistinctEventIdsForBoothComments(TargetType.BOOTH, boothId)) {
            if (eid != null) {
                nonNullEventOrder.add(eid);
            }
        }
        for (Long eid : boothLikeRepository.findDistinctEventIdsForBoothLikes(boothId)) {
            if (eid != null) {
                nonNullEventOrder.add(eid);
            }
        }
        likesByEvent.keySet().stream().filter(Objects::nonNull).forEach(nonNullEventOrder::add);
        commentsByEvent.keySet().stream().filter(Objects::nonNull).forEach(nonNullEventOrder::add);

        List<BoothOperatorDashboardResponseDto.EventEngagementDto> out = new ArrayList<>();
        for (Long eventId : nonNullEventOrder) {
            String title = eventRepository
                    .findById(eventId)
                    .map(e -> e.getTitle() != null ? e.getTitle().trim() : "")
                    .filter(t -> !t.isBlank())
                    .orElse("이벤트 #" + eventId);
            out.add(buildOneEngagement(boothId, eventId, title, likesByEvent, commentsByEvent));
        }

        boolean nullBucket =
                likesByEvent.getOrDefault(null, 0L) > 0L
                        || commentsByEvent.getOrDefault(null, 0L) > 0L
                        || commentRepository.existsRootBoothCommentWithoutEventContext(TargetType.BOOTH, boothId);
        if (nullBucket) {
            out.add(
                    buildOneEngagement(
                            boothId,
                            null,
                            "이벤트 미지정 (누적)",
                            likesByEvent,
                            commentsByEvent));
        }
        return out;
    }

    private BoothOperatorDashboardResponseDto.EventEngagementDto buildOneEngagement(
            Long boothId,
            Long eventId,
            String eventTitle,
            Map<Long, Long> likesByEvent,
            Map<Long, Long> commentsByEvent) {
        long likeCount = likesByEvent.getOrDefault(eventId, 0L);
        long commentCount = commentsByEvent.getOrDefault(eventId, 0L);
        List<Comment> rows =
                commentRepository.findRecentRootBoothCommentsForEventContext(
                        TargetType.BOOTH, boothId, eventId, PageRequest.of(0, 20));
        List<BoothOperatorDashboardResponseDto.RecentCommentSnippetDto> snippets = new ArrayList<>();
        for (Comment c : rows) {
            String author = "익명";
            if (!Boolean.TRUE.equals(c.getIsAnonymous()) && c.getMember() != null) {
                String n = c.getMember().getName();
                author = n != null && !n.isBlank() ? n : "회원";
            }
            snippets.add(
                    BoothOperatorDashboardResponseDto.RecentCommentSnippetDto.builder()
                            .id(c.getId())
                            .content(c.getContent())
                            .authorDisplayName(author)
                            .edited(c.getEditedAt() != null)
                            .createdAt(
                                    c.getCreatedAt() == null
                                            ? ""
                                            : c.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                            .build());
        }
        return BoothOperatorDashboardResponseDto.EventEngagementDto.builder()
                .eventId(eventId)
                .eventTitle(eventTitle)
                .likeCount(likeCount)
                .commentCount(commentCount)
                .recentComments(snippets)
                .build();
    }
}
