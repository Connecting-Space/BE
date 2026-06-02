package CS.back.domain.analytics.service;

import CS.back.domain.analytics.dto.AdminAnalyticsHourlyTrendResponseDto;
import CS.back.domain.analytics.dto.AdminAnalyticsLogItemDto;
import CS.back.domain.analytics.dto.AdminAnalyticsLogPageResponseDto;
import CS.back.domain.analytics.dto.AdminAnalyticsOverviewResponseDto;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsDeviceType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.dashboard.dto.DashboardTrendPointDto;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.util.AnalyticsDateTimeSupport;
import CS.back.global.util.ApiDateTimeFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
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

    private static final int TOP_LIMIT = 8;

    private final AnalyticsLogRepository analyticsLogRepository;
    private final EventRepository eventRepository;
    private final BoothRepository boothRepository;
    private final MemberRepository memberRepository;
    private final AnalyticsSessionAggregator sessionAggregator;
    private final AdminAnalyticsMemberFilterResolver memberFilterResolver;

    @Override
    public AdminAnalyticsLogPageResponseDto getLogs(
            Long eventId,
            Long boothId,
            AnalyticsActionType actionType,
            Long memberFilterId,
            String memberName,
            String memberEmail,
            String visitorUuid,
            String actorKey,
            String clientIp,
            int page,
            int size) {
        AdminAnalyticsMemberFilter memberFilter =
                memberFilterResolver.resolve(memberFilterId, memberName, memberEmail);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 200);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<AnalyticsLog> logPage =
                analyticsLogRepository.findAllWithFilters(
                        eventId,
                        boothId,
                        actionType,
                        memberFilter.applyMemberIds(),
                        memberFilter.memberIds(),
                        normalize(visitorUuid),
                        normalize(actorKey),
                        normalize(clientIp),
                        pageable);

        Map<Long, String> memberNames = loadMemberNames(logPage.getContent());
        Map<Long, String> eventTitles = loadEventTitles(logPage.getContent());
        Map<Long, String> boothNames = loadBoothNames(logPage.getContent());

        return AdminAnalyticsLogPageResponseDto.builder()
                .content(logPage.getContent().stream()
                        .map(log -> toItemDto(log, memberNames, eventTitles, boothNames))
                        .toList())
                .page(logPage.getNumber())
                .size(logPage.getSize())
                .totalElements(logPage.getTotalElements())
                .totalPages(logPage.getTotalPages())
                .hasNext(logPage.hasNext())
                .build();
    }

    @Override
    public AdminAnalyticsOverviewResponseDto getOverview(
            Long eventId,
            Long boothId,
            AnalyticsActionType actionType,
            Long memberFilterId,
            String memberName,
            String memberEmail,
            String visitorUuid,
            String actorKey,
            String clientIp) {
        AdminAnalyticsMemberFilter memberFilter =
                memberFilterResolver.resolve(memberFilterId, memberName, memberEmail);
        boolean applyMemberIds = memberFilter.applyMemberIds();
        List<Long> memberIds = memberFilter.memberIds();
        String actionTypeParam = AdminAnalyticsOverviewSupport.actionTypeParam(actionType);
        String visitor = normalize(visitorUuid);
        String actor = normalize(actorKey);
        String ip = normalize(clientIp);

        LocalDate today = AnalyticsDateTimeSupport.todayKst();
        LocalDateTime since60 = AdminAnalyticsOverviewSupport.sinceDays(60);
        LocalDateTime since30 = AdminAnalyticsOverviewSupport.sinceDays(30);
        LocalDateTime since7 = AdminAnalyticsOverviewSupport.sinceDays(7);

        List<AnalyticsActionType> viewActionTypes =
                AdminAnalyticsOverviewSupport.viewActionTypesForQuery(actionType);
        List<AnalyticsActionType> engagementActionTypes =
                AdminAnalyticsOverviewSupport.engagementActionTypesForQuery(actionType);

        List<AnalyticsLog> viewLogs60 =
                viewActionTypes.isEmpty()
                        ? List.of()
                        : analyticsLogRepository.findLogsForAdminFiltersSince(
                                since60,
                                eventId,
                                boothId,
                                actionType,
                                applyMemberIds,
                                memberIds,
                                visitor,
                                actor,
                                ip,
                                viewActionTypes);

        List<AnalyticsLog> viewLogs30 = filterLogsSince(viewLogs60, since30);

        Map<LocalDate, Long> viewSessionsByDay60 = sessionAggregator.countVisitorSessionsByDay(viewLogs60);
        Map<LocalDate, Long> viewByDay30 = new HashMap<>();
        for (int i = 29; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            viewByDay30.put(day, viewSessionsByDay60.getOrDefault(day, 0L));
        }

        Map<LocalDate, Long> engagementByDay60 =
                AdminAnalyticsOverviewSupport.toCountByDay(
                        analyticsLogRepository.countByDayForAdminFilters(
                                since60,
                                eventId,
                                boothId,
                                actionTypeParam,
                                applyMemberIds,
                                memberIds,
                                visitor,
                                actor,
                                ip,
                                AdminAnalyticsOverviewSupport.ENGAGEMENT_ACTION_NAMES));

        Map<LocalDate, Long> memberByDay7 =
                AdminAnalyticsOverviewSupport.toCountByDay(
                        analyticsLogRepository.countByDayForAdminFilters(
                                since7,
                                eventId,
                                boothId,
                                actionTypeParam,
                                applyMemberIds,
                                memberIds,
                                visitor,
                                actor,
                                ip,
                                AdminAnalyticsOverviewSupport.MEMBER_ACTION_NAMES));

        Map<LocalDate, Long> engagementByDay30 = new HashMap<>();
        for (int i = 29; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            engagementByDay30.put(day, engagementByDay60.getOrDefault(day, 0L));
        }

        long view7 = sessionAggregator.sumDailyRange(viewSessionsByDay60, today, 6, 0);
        long viewPrev7 = sessionAggregator.sumDailyRange(viewSessionsByDay60, today, 13, 7);
        long view30 = sessionAggregator.sumDailyRange(viewSessionsByDay60, today, 29, 0);
        long viewPrev30 = sessionAggregator.sumDailyRange(viewSessionsByDay60, today, 59, 30);

        long eng7 = AdminAnalyticsOverviewSupport.sumDailyRange(engagementByDay60, today, 6, 0);
        long engPrev7 = AdminAnalyticsOverviewSupport.sumDailyRange(engagementByDay60, today, 13, 7);
        long eng30 = AdminAnalyticsOverviewSupport.sumDailyRange(engagementByDay60, today, 29, 0);
        long engPrev30 = AdminAnalyticsOverviewSupport.sumDailyRange(engagementByDay60, today, 59, 30);

        long totalLogs30d =
                analyticsLogRepository.countAllLogsForAdminFilters(
                        since30, eventId, boothId, actionTypeParam, applyMemberIds, memberIds, visitor, actor, ip);

        long viewEvents30d = sessionAggregator.countVisitorSessions(viewLogs30);

        long uniqueActors30d =
                analyticsLogRepository.countDistinctActorsForAdminFilters(
                        since30, eventId, boothId, actionTypeParam, applyMemberIds, memberIds, visitor, actor, ip);

        long engagements30d =
                engagementActionTypes.isEmpty()
                        ? 0L
                        : analyticsLogRepository.countLogsForAdminFilters(
                                since30,
                                eventId,
                                boothId,
                                actionTypeParam,
                                applyMemberIds,
                                memberIds,
                                visitor,
                                actor,
                                ip,
                                engagementActionTypes.stream().map(Enum::name).toList());

        long memberSignups7d =
                analyticsLogRepository.countLogsForAdminFilters(
                        since7,
                        eventId,
                        boothId,
                        actionTypeParam,
                        applyMemberIds,
                        memberIds,
                        visitor,
                        actor,
                        ip,
                        List.of("MEMBER_SIGNUP"));

        long memberLogins7d =
                analyticsLogRepository.countLogsForAdminFilters(
                        since7,
                        eventId,
                        boothId,
                        actionTypeParam,
                        applyMemberIds,
                        memberIds,
                        visitor,
                        actor,
                        ip,
                        List.of("MEMBER_LOGIN"));

        long eventViews30d = sessionAggregator.countSessionsForActionType(viewLogs30, "EVENT_VIEW");
        long boothViews30d = sessionAggregator.countSessionsForActionType(viewLogs30, "BOOTH_VIEW");
        long boardViews30d = sessionAggregator.countSessionsForActionType(viewLogs30, "BOARD_VIEW");
        long boothLikes30d =
                countSingleAction(since30, eventId, boothId, actionTypeParam, applyMemberIds, memberIds, visitor, actor, ip, "BOOTH_LIKE");
        long eventLikes30d =
                countSingleAction(since30, eventId, boothId, actionTypeParam, applyMemberIds, memberIds, visitor, actor, ip, "EVENT_LIKE");
        long comments30d =
                countSingleAction(since30, eventId, boothId, actionTypeParam, applyMemberIds, memberIds, visitor, actor, ip, "COMMENT");
        long externalLinkClicks30d =
                countSingleAction(
                        since30, eventId, boothId, actionTypeParam, applyMemberIds, memberIds, visitor, actor, ip, "EXTERNAL_LINK_CLICK");
        long boothOperations30d =
                analyticsLogRepository.countLogsForAdminFilters(
                        since30,
                        eventId,
                        boothId,
                        actionTypeParam,
                        applyMemberIds,
                        memberIds,
                        visitor,
                        actor,
                        ip,
                        AdminAnalyticsOverviewSupport.BOOTH_OPERATION_ACTION_NAMES);

        List<AdminAnalyticsOverviewResponseDto.ActionBreakdownDto> breakdown =
                buildActionBreakdown(since30, eventId, boothId, actionTypeParam, applyMemberIds, memberIds, visitor, actor, ip, viewLogs30);

        List<AdminAnalyticsOverviewResponseDto.DeviceMixDto> deviceTypeMix = buildDeviceTypeMix(viewLogs30);

        List<AdminAnalyticsOverviewResponseDto.EngagementMixDto> engagementMix =
                buildEngagementMix(breakdown, viewEvents30d);

        List<AdminAnalyticsOverviewResponseDto.TopEventDto> topEvents =
                eventId == null ? buildTopEventsByViewSessions(viewLogs30, TOP_LIMIT) : List.of();

        List<AdminAnalyticsOverviewResponseDto.TopBoothDto> topBoothsByViews =
                buildTopBoothsByViewSessions(viewLogs30, TOP_LIMIT);

        List<AdminAnalyticsOverviewResponseDto.TopBoothDto> topBoothsByEngagement =
                buildTopBooths(
                        analyticsLogRepository.findTopBoothsForAdmin(
                                since30,
                                eventId,
                                boothId,
                                actionTypeParam,
                                applyMemberIds,
                                memberIds,
                                visitor,
                                actor,
                                ip,
                                AdminAnalyticsOverviewSupport.ENGAGEMENT_ACTION_NAMES,
                                TOP_LIMIT));

        return AdminAnalyticsOverviewResponseDto.builder()
                .totalLogs30d(totalLogs30d)
                .viewEvents30d(viewEvents30d)
                .uniqueActors30d(uniqueActors30d)
                .engagements30d(engagements30d)
                .memberSignups7d(memberSignups7d)
                .memberLogins7d(memberLogins7d)
                .eventViews30d(eventViews30d)
                .boothViews30d(boothViews30d)
                .boardViews30d(boardViews30d)
                .boothLikes30d(boothLikes30d)
                .eventLikes30d(eventLikes30d)
                .comments30d(comments30d)
                .externalLinkClicks30d(externalLinkClicks30d)
                .boothOperations30d(boothOperations30d)
                .viewTrendChangePct7d(AdminAnalyticsOverviewSupport.percentChange(viewPrev7, view7))
                .engagementTrendChangePct7d(AdminAnalyticsOverviewSupport.percentChange(engPrev7, eng7))
                .viewTrendChangePct30d(AdminAnalyticsOverviewSupport.percentChange(viewPrev30, view30))
                .engagementTrendChangePct30d(AdminAnalyticsOverviewSupport.percentChange(engPrev30, eng30))
                .dailyViewTrend(sessionAggregator.buildDailyTrend(viewByDay30, 7))
                .dailyViewTrend30(sessionAggregator.buildDailyTrend(viewByDay30, 30))
                .weeklyViewTrend(
                        sessionAggregator.buildWeeklyTrend(
                                sessionAggregator.sumDailySessionsIntoWeeks(viewSessionsByDay60), 4))
                .dailyEngagementTrend(AdminAnalyticsOverviewSupport.buildDailyTrend(engagementByDay30, 7))
                .dailyEngagementTrend30(AdminAnalyticsOverviewSupport.buildDailyTrend(engagementByDay30, 30))
                .weeklyEngagementTrend(
                        AdminAnalyticsOverviewSupport.buildWeeklyTrend(
                                AdminAnalyticsOverviewSupport.countByWeekStart(engagementByDay60), 4))
                .dailyMemberTrend(AdminAnalyticsOverviewSupport.buildDailyTrend(memberByDay7, 7))
                .actionBreakdown(breakdown)
                .engagementMix(engagementMix)
                .topEventsByViews(topEvents)
                .topBoothsByViews(topBoothsByViews)
                .topBoothsByEngagement(topBoothsByEngagement)
                .deviceTypeMix(deviceTypeMix)
                .build();
    }

    @Override
    public AdminAnalyticsHourlyTrendResponseDto getHourlyTrendForDate(
            Long eventId,
            Long boothId,
            AnalyticsActionType actionType,
            Long memberFilterId,
            String memberName,
            String memberEmail,
            String visitorUuid,
            String actorKey,
            String clientIp,
            LocalDate date) {
        LocalDate targetDate = date != null ? date : AnalyticsDateTimeSupport.todayKst();
        AdminAnalyticsMemberFilter memberFilter =
                memberFilterResolver.resolve(memberFilterId, memberName, memberEmail);
        String visitor = normalize(visitorUuid);
        String actor = normalize(actorKey);
        String ip = normalize(clientIp);

        List<AnalyticsActionType> viewActionTypes =
                AdminAnalyticsOverviewSupport.viewActionTypesForQuery(actionType);
        if (viewActionTypes.isEmpty()) {
            return AdminAnalyticsHourlyTrendResponseDto.builder()
                    .date(targetDate.toString())
                    .hourlyTrend(buildEmptyHourlyTrend())
                    .build();
        }

        AnalyticsDateTimeSupport.KstDayUtcRange dayRange = AnalyticsDateTimeSupport.kstDayToUtcRange(targetDate);
        List<AnalyticsLog> dayLogs =
                analyticsLogRepository
                        .findLogsForAdminFiltersSince(
                                dayRange.sinceInclusive(),
                                eventId,
                                boothId,
                                actionType,
                                memberFilter.applyMemberIds(),
                                memberFilter.memberIds(),
                                visitor,
                                actor,
                                ip,
                                viewActionTypes)
                        .stream()
                        .filter(log -> log.getCreatedAt() != null
                                && !log.getCreatedAt().isBefore(dayRange.sinceInclusive())
                                && log.getCreatedAt().isBefore(dayRange.untilExclusive()))
                        .toList();

        return AdminAnalyticsHourlyTrendResponseDto.builder()
                .date(targetDate.toString())
                .hourlyTrend(buildHourlyVisitorTrendForDay(dayLogs))
                .build();
    }

    private List<DashboardTrendPointDto> buildEmptyHourlyTrend() {
        List<DashboardTrendPointDto> points = new ArrayList<>(24);
        for (int hour = 0; hour < 24; hour++) {
            points.add(DashboardTrendPointDto.builder()
                    .label(String.format("%02d시", hour))
                    .value(0L)
                    .build());
        }
        return points;
    }

    private List<DashboardTrendPointDto> buildHourlyVisitorTrendForDay(List<AnalyticsLog> dayLogs) {
        List<DashboardTrendPointDto> points = new ArrayList<>(24);
        for (int hour = 0; hour < 24; hour++) {
            int h = hour;
            List<AnalyticsLog> hourLogs = dayLogs.stream()
                    .filter(log -> log.getCreatedAt() != null
                            && AnalyticsDateTimeSupport.kstHour(log.getCreatedAt()) == h)
                    .toList();
            long sessions = hourLogs.isEmpty() ? 0L : sessionAggregator.countVisitorSessions(hourLogs);
            points.add(DashboardTrendPointDto.builder()
                    .label(String.format("%02d시", hour))
                    .value(sessions)
                    .build());
        }
        return points;
    }

    private long countSingleAction(
            java.time.LocalDateTime since,
            Long eventId,
            Long boothId,
            String actionTypeParam,
            boolean applyMemberIds,
            List<Long> memberIds,
            String visitor,
            String actor,
            String clientIp,
            String actionName) {
        return analyticsLogRepository.countLogsForAdminFilters(
                since,
                eventId,
                boothId,
                actionTypeParam,
                applyMemberIds,
                memberIds,
                visitor,
                actor,
                clientIp,
                List.of(actionName));
    }

    private List<AnalyticsLog> filterLogsSince(List<AnalyticsLog> logs, LocalDateTime since) {
        if (logs == null || logs.isEmpty()) {
            return List.of();
        }
        return logs.stream()
                .filter(log -> log.getCreatedAt() != null && !log.getCreatedAt().isBefore(since))
                .toList();
    }

    private List<AdminAnalyticsOverviewResponseDto.ActionBreakdownDto> buildActionBreakdown(
            LocalDateTime since30,
            Long eventId,
            Long boothId,
            String actionTypeParam,
            boolean applyMemberIds,
            List<Long> memberIds,
            String visitor,
            String actor,
            String clientIp,
            List<AnalyticsLog> viewLogs30) {
        List<AdminAnalyticsOverviewResponseDto.ActionBreakdownDto> breakdown = new ArrayList<>();
        for (AnalyticsLogRepository.AdminActionCountProjection row :
                analyticsLogRepository.countByActionTypeForAdminFilters(
                        since30, eventId, boothId, actionTypeParam, applyMemberIds, memberIds, visitor, actor, clientIp)) {
            if (row.getActionType() == null) {
                continue;
            }
            String type = row.getActionType();
            long count = row.getCnt() == null ? 0L : row.getCnt();
            if (AdminAnalyticsOverviewSupport.VIEW_ACTION_NAMES.contains(type)) {
                count = sessionAggregator.countSessionsForActionType(viewLogs30, type);
            }
            breakdown.add(
                    AdminAnalyticsOverviewResponseDto.ActionBreakdownDto.builder()
                            .actionType(type)
                            .label(AdminAnalyticsOverviewSupport.labelForAction(type))
                            .count(count)
                            .build());
        }
        breakdown.sort(Comparator.comparingLong(AdminAnalyticsOverviewResponseDto.ActionBreakdownDto::getCount)
                .reversed());
        return breakdown;
    }

    private List<AdminAnalyticsOverviewResponseDto.TopEventDto> buildTopEventsByViewSessions(
            List<AnalyticsLog> viewLogs30, int limit) {
        if (viewLogs30 == null || viewLogs30.isEmpty()) {
            return List.of();
        }
        Map<Long, List<AnalyticsLog>> byEvent = new HashMap<>();
        for (AnalyticsLog log : viewLogs30) {
            if (log.getEventId() == null) {
                continue;
            }
            byEvent.computeIfAbsent(log.getEventId(), k -> new ArrayList<>()).add(log);
        }
        List<Map.Entry<Long, Long>> ranked = new ArrayList<>();
        for (Map.Entry<Long, List<AnalyticsLog>> entry : byEvent.entrySet()) {
            ranked.add(Map.entry(entry.getKey(), sessionAggregator.countVisitorSessions(entry.getValue())));
        }
        ranked.sort(Comparator.comparingLong(Map.Entry<Long, Long>::getValue).reversed());
        Map<Long, Event> eventMap = loadEventsFromIds(
                ranked.stream().limit(limit).map(Map.Entry::getKey).toList());
        List<AdminAnalyticsOverviewResponseDto.TopEventDto> result = new ArrayList<>();
        for (Map.Entry<Long, Long> entry : ranked.stream().limit(limit).toList()) {
            Event event = eventMap.get(entry.getKey());
            result.add(
                    AdminAnalyticsOverviewResponseDto.TopEventDto.builder()
                            .eventId(entry.getKey())
                            .eventTitle(resolveEventTitle(event))
                            .count(entry.getValue())
                            .build());
        }
        return result;
    }

    private List<AdminAnalyticsOverviewResponseDto.TopBoothDto> buildTopBoothsByViewSessions(
            List<AnalyticsLog> viewLogs30, int limit) {
        if (viewLogs30 == null || viewLogs30.isEmpty()) {
            return List.of();
        }
        Map<Long, List<AnalyticsLog>> byBooth = new HashMap<>();
        for (AnalyticsLog log : viewLogs30) {
            if (log.getBoothId() == null) {
                continue;
            }
            byBooth.computeIfAbsent(log.getBoothId(), k -> new ArrayList<>()).add(log);
        }
        List<Map.Entry<Long, Long>> ranked = new ArrayList<>();
        for (Map.Entry<Long, List<AnalyticsLog>> entry : byBooth.entrySet()) {
            ranked.add(Map.entry(entry.getKey(), sessionAggregator.countVisitorSessions(entry.getValue())));
        }
        ranked.sort(Comparator.comparingLong(Map.Entry<Long, Long>::getValue).reversed());
        Set<Long> ids = ranked.stream().limit(limit).map(Map.Entry::getKey).collect(Collectors.toSet());
        Map<Long, Booth> boothMap =
                ids.isEmpty()
                        ? Map.of()
                        : boothRepository.findAllById(ids).stream()
                                .collect(Collectors.toMap(Booth::getId, Function.identity()));
        List<AdminAnalyticsOverviewResponseDto.TopBoothDto> result = new ArrayList<>();
        for (Map.Entry<Long, Long> entry : ranked.stream().limit(limit).toList()) {
            Booth booth = boothMap.get(entry.getKey());
            result.add(
                    AdminAnalyticsOverviewResponseDto.TopBoothDto.builder()
                            .boothId(entry.getKey())
                            .boothTitle(resolveBoothName(booth))
                            .count(entry.getValue())
                            .build());
        }
        return result;
    }

    private Map<Long, Event> loadEventsFromIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return eventRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Event::getId, Function.identity()));
    }

    private List<AdminAnalyticsOverviewResponseDto.EngagementMixDto> buildEngagementMix(
            List<AdminAnalyticsOverviewResponseDto.ActionBreakdownDto> breakdown, long viewSessions30d) {
        long views = viewSessions30d;
        long engagements = 0L;
        long boothOps = 0L;
        long members = 0L;
        long legacy = 0L;

        for (AdminAnalyticsOverviewResponseDto.ActionBreakdownDto row : breakdown) {
            String type = row.getActionType();
            long count = row.getCount();
            if (AdminAnalyticsOverviewSupport.VIEW_ACTION_NAMES.contains(type)) {
                continue;
            } else if (AdminAnalyticsOverviewSupport.ENGAGEMENT_ACTION_NAMES.contains(type)) {
                engagements += count;
            } else if (AdminAnalyticsOverviewSupport.BOOTH_OPERATION_ACTION_NAMES.contains(type)) {
                boothOps += count;
            } else if (AdminAnalyticsOverviewSupport.MEMBER_ACTION_NAMES.contains(type)) {
                members += count;
            } else {
                legacy += count;
            }
        }

        List<AdminAnalyticsOverviewResponseDto.EngagementMixDto> mix = new ArrayList<>();
        addMixIfPositive(mix, "views", "조회", views);
        addMixIfPositive(mix, "engagements", "참여(좋아요·댓글·링크·공유)", engagements);
        addMixIfPositive(mix, "booth_ops", "부스 운영", boothOps);
        addMixIfPositive(mix, "members", "회원 활동", members);
        addMixIfPositive(mix, "legacy", "레거시/기타", legacy);
        return mix;
    }

    private void addMixIfPositive(
            List<AdminAnalyticsOverviewResponseDto.EngagementMixDto> mix, String key, String label, long count) {
        if (count <= 0L) {
            return;
        }
        mix.add(
                AdminAnalyticsOverviewResponseDto.EngagementMixDto.builder()
                        .key(key)
                        .label(label)
                        .count(count)
                        .build());
    }

    private List<AdminAnalyticsOverviewResponseDto.TopBoothDto> buildTopBooths(
            List<AnalyticsLogRepository.AdminTopBoothProjection> rows) {
        Set<Long> ids = new HashSet<>();
        for (AnalyticsLogRepository.AdminTopBoothProjection row : rows) {
            if (row.getBoothId() != null) {
                ids.add(row.getBoothId());
            }
        }
        Map<Long, Booth> boothMap =
                ids.isEmpty()
                        ? Map.of()
                        : boothRepository.findAllById(ids).stream()
                                .collect(Collectors.toMap(Booth::getId, Function.identity()));

        List<AdminAnalyticsOverviewResponseDto.TopBoothDto> result = new ArrayList<>();
        for (AnalyticsLogRepository.AdminTopBoothProjection row : rows) {
            if (row.getBoothId() == null) {
                continue;
            }
            Booth booth = boothMap.get(row.getBoothId());
            result.add(
                    AdminAnalyticsOverviewResponseDto.TopBoothDto.builder()
                            .boothId(row.getBoothId())
                            .boothTitle(resolveBoothName(booth))
                            .count(row.getCnt() == null ? 0L : row.getCnt())
                            .build());
        }
        return result;
    }

    private Map<Long, String> loadMemberNames(List<AnalyticsLog> logs) {
        Set<Long> ids = new HashSet<>();
        for (AnalyticsLog log : logs) {
            if (log.getMemberId() != null) {
                ids.add(log.getMemberId());
            }
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        return memberRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Member::getId, Member::getName, (a, b) -> a));
    }

    private Map<Long, String> loadEventTitles(List<AnalyticsLog> logs) {
        Set<Long> ids = new HashSet<>();
        for (AnalyticsLog log : logs) {
            if (log.getEventId() != null) {
                ids.add(log.getEventId());
            }
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        return eventRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Event::getId, this::resolveEventTitle, (a, b) -> a));
    }

    private Map<Long, String> loadBoothNames(List<AnalyticsLog> logs) {
        Set<Long> ids = new HashSet<>();
        for (AnalyticsLog log : logs) {
            if (log.getBoothId() != null) {
                ids.add(log.getBoothId());
            }
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        return boothRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Booth::getId, this::resolveBoothName, (a, b) -> a));
    }

    private String resolveEventTitle(Event event) {
        if (event == null || event.getTitle() == null) {
            return null;
        }
        String trimmed = event.getTitle().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String resolveBoothName(Booth booth) {
        if (booth == null || booth.getName() == null) {
            return null;
        }
        String trimmed = booth.getName().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private AdminAnalyticsLogItemDto toItemDto(
            AnalyticsLog log,
            Map<Long, String> memberNames,
            Map<Long, String> eventTitles,
            Map<Long, String> boothNames) {
        Long memberId = log.getMemberId();
        Long eventId = log.getEventId();
        Long boothId = log.getBoothId();
        return AdminAnalyticsLogItemDto.builder()
                .id(log.getId())
                .eventId(eventId)
                .eventTitle(eventId == null ? null : eventTitles.get(eventId))
                .boothId(boothId)
                .boothName(boothId == null ? null : boothNames.get(boothId))
                .actionType(log.getActionType())
                .memberId(memberId)
                .memberName(memberId == null ? null : memberNames.get(memberId))
                .visitorUuid(log.getVisitorUuid())
                .actorKey(log.getActorKey())
                .targetKey(log.getTargetKey())
                .clientIp(log.getClientIp())
                .deviceType(log.getDeviceType() != null ? log.getDeviceType().name() : null)
                .createdAt(ApiDateTimeFormat.format(log.getCreatedAt()))
                .build();
    }

    private List<AdminAnalyticsOverviewResponseDto.DeviceMixDto> buildDeviceTypeMix(List<AnalyticsLog> viewLogs30) {
        if (viewLogs30 == null || viewLogs30.isEmpty()) {
            return List.of();
        }
        Map<String, List<AnalyticsLog>> byBucket = new HashMap<>();
        for (AnalyticsLog log : viewLogs30) {
            String bucket = deviceBucket(log.getDeviceType());
            byBucket.computeIfAbsent(bucket, k -> new ArrayList<>()).add(log);
        }
        List<AdminAnalyticsOverviewResponseDto.DeviceMixDto> result = new ArrayList<>();
        for (String bucket : List.of("DESKTOP", "MOBILE", "OTHER")) {
            List<AnalyticsLog> logs = byBucket.get(bucket);
            if (logs == null || logs.isEmpty()) {
                continue;
            }
            result.add(
                    AdminAnalyticsOverviewResponseDto.DeviceMixDto.builder()
                            .key(bucket)
                            .label(deviceBucketLabel(bucket))
                            .count(sessionAggregator.countVisitorSessions(logs))
                            .build());
        }
        return result;
    }

    private static String deviceBucket(AnalyticsDeviceType deviceType) {
        if (deviceType == AnalyticsDeviceType.DESKTOP) {
            return "DESKTOP";
        }
        if (deviceType == AnalyticsDeviceType.MOBILE || deviceType == AnalyticsDeviceType.TABLET) {
            return "MOBILE";
        }
        return "OTHER";
    }

    private static String deviceBucketLabel(String bucket) {
        return switch (bucket) {
            case "DESKTOP" -> "웹(PC)";
            case "MOBILE" -> "모바일·태블릿";
            default -> "미상";
        };
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
