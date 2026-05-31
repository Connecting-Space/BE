package CS.back.domain.analytics.service;

import CS.back.domain.analytics.dto.AdminAnalyticsLogItemDto;
import CS.back.domain.analytics.dto.AdminAnalyticsLogPageResponseDto;
import CS.back.domain.analytics.dto.AdminAnalyticsOverviewResponseDto;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.util.ApiDateTimeFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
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

    @Override
    public AdminAnalyticsLogPageResponseDto getLogs(
            Long eventId,
            Long boothId,
            AnalyticsActionType actionType,
            Long memberId,
            String visitorUuid,
            String actorKey,
            int page,
            int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 200);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<AnalyticsLog> logPage =
                analyticsLogRepository.findAllWithFilters(
                        eventId,
                        boothId,
                        actionType,
                        memberId,
                        normalize(visitorUuid),
                        normalize(actorKey),
                        pageable);

        Map<Long, String> memberNames = loadMemberNames(logPage.getContent());

        return AdminAnalyticsLogPageResponseDto.builder()
                .content(logPage.getContent().stream()
                        .map(log -> toItemDto(log, memberNames))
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
            Long memberId,
            String visitorUuid,
            String actorKey) {
        String actionTypeParam = AdminAnalyticsOverviewSupport.actionTypeParam(actionType);
        String visitor = normalize(visitorUuid);
        String actor = normalize(actorKey);

        LocalDate today = LocalDate.now();
        LocalDateTime since60 = AdminAnalyticsOverviewSupport.sinceDays(60);
        LocalDateTime since30 = AdminAnalyticsOverviewSupport.sinceDays(30);
        LocalDateTime since7 = AdminAnalyticsOverviewSupport.sinceDays(7);

        Map<LocalDate, Long> viewByDay60 =
                AdminAnalyticsOverviewSupport.toCountByDay(
                        analyticsLogRepository.countByDayForAdminFilters(
                                since60,
                                eventId,
                                boothId,
                                actionTypeParam,
                                memberId,
                                visitor,
                                actor,
                                AdminAnalyticsOverviewSupport.VIEW_ACTION_NAMES));

        Map<LocalDate, Long> engagementByDay60 =
                AdminAnalyticsOverviewSupport.toCountByDay(
                        analyticsLogRepository.countByDayForAdminFilters(
                                since60,
                                eventId,
                                boothId,
                                actionTypeParam,
                                memberId,
                                visitor,
                                actor,
                                AdminAnalyticsOverviewSupport.ENGAGEMENT_ACTION_NAMES));

        Map<LocalDate, Long> memberByDay7 =
                AdminAnalyticsOverviewSupport.toCountByDay(
                        analyticsLogRepository.countByDayForAdminFilters(
                                since7,
                                eventId,
                                boothId,
                                actionTypeParam,
                                memberId,
                                visitor,
                                actor,
                                AdminAnalyticsOverviewSupport.MEMBER_ACTION_NAMES));

        Map<LocalDate, Long> viewByDay30 = new HashMap<>();
        Map<LocalDate, Long> engagementByDay30 = new HashMap<>();
        for (int i = 29; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            viewByDay30.put(day, viewByDay60.getOrDefault(day, 0L));
            engagementByDay30.put(day, engagementByDay60.getOrDefault(day, 0L));
        }

        long view7 = AdminAnalyticsOverviewSupport.sumDailyRange(viewByDay60, today, 6, 0);
        long viewPrev7 = AdminAnalyticsOverviewSupport.sumDailyRange(viewByDay60, today, 13, 7);
        long view30 = AdminAnalyticsOverviewSupport.sumDailyRange(viewByDay60, today, 29, 0);
        long viewPrev30 = AdminAnalyticsOverviewSupport.sumDailyRange(viewByDay60, today, 59, 30);

        long eng7 = AdminAnalyticsOverviewSupport.sumDailyRange(engagementByDay60, today, 6, 0);
        long engPrev7 = AdminAnalyticsOverviewSupport.sumDailyRange(engagementByDay60, today, 13, 7);
        long eng30 = AdminAnalyticsOverviewSupport.sumDailyRange(engagementByDay60, today, 29, 0);
        long engPrev30 = AdminAnalyticsOverviewSupport.sumDailyRange(engagementByDay60, today, 59, 30);

        long totalLogs30d =
                analyticsLogRepository.countAllLogsForAdminFilters(
                        since30, eventId, boothId, actionTypeParam, memberId, visitor, actor);

        long viewEvents30d =
                analyticsLogRepository.countLogsForAdminFilters(
                        since30,
                        eventId,
                        boothId,
                        actionTypeParam,
                        memberId,
                        visitor,
                        actor,
                        AdminAnalyticsOverviewSupport.VIEW_ACTION_NAMES);

        long uniqueActors30d =
                analyticsLogRepository.countDistinctActorsForAdminFilters(
                        since30, eventId, boothId, actionTypeParam, memberId, visitor, actor);

        long engagements30d =
                analyticsLogRepository.countLogsForAdminFilters(
                        since30,
                        eventId,
                        boothId,
                        actionTypeParam,
                        memberId,
                        visitor,
                        actor,
                        AdminAnalyticsOverviewSupport.ENGAGEMENT_ACTION_NAMES);

        long memberSignups7d =
                analyticsLogRepository.countLogsForAdminFilters(
                        since7,
                        eventId,
                        boothId,
                        actionTypeParam,
                        memberId,
                        visitor,
                        actor,
                        List.of("MEMBER_SIGNUP"));

        long memberLogins7d =
                analyticsLogRepository.countLogsForAdminFilters(
                        since7,
                        eventId,
                        boothId,
                        actionTypeParam,
                        memberId,
                        visitor,
                        actor,
                        List.of("MEMBER_LOGIN"));

        long eventViews30d = countSingleAction(since30, eventId, boothId, actionTypeParam, memberId, visitor, actor, "EVENT_VIEW");
        long boothViews30d = countSingleAction(since30, eventId, boothId, actionTypeParam, memberId, visitor, actor, "BOOTH_VIEW");
        long boardViews30d = countSingleAction(since30, eventId, boothId, actionTypeParam, memberId, visitor, actor, "BOARD_VIEW");
        long boothLikes30d = countSingleAction(since30, eventId, boothId, actionTypeParam, memberId, visitor, actor, "BOOTH_LIKE");
        long eventLikes30d = countSingleAction(since30, eventId, boothId, actionTypeParam, memberId, visitor, actor, "EVENT_LIKE");
        long comments30d = countSingleAction(since30, eventId, boothId, actionTypeParam, memberId, visitor, actor, "COMMENT");
        long externalLinkClicks30d =
                countSingleAction(since30, eventId, boothId, actionTypeParam, memberId, visitor, actor, "EXTERNAL_LINK_CLICK");
        long boothOperations30d =
                analyticsLogRepository.countLogsForAdminFilters(
                        since30,
                        eventId,
                        boothId,
                        actionTypeParam,
                        memberId,
                        visitor,
                        actor,
                        AdminAnalyticsOverviewSupport.BOOTH_OPERATION_ACTION_NAMES);

        List<AdminAnalyticsOverviewResponseDto.ActionBreakdownDto> breakdown = new ArrayList<>();
        for (AnalyticsLogRepository.AdminActionCountProjection row :
                analyticsLogRepository.countByActionTypeForAdminFilters(
                        since30, eventId, boothId, actionTypeParam, memberId, visitor, actor)) {
            if (row.getActionType() == null) {
                continue;
            }
            breakdown.add(
                    AdminAnalyticsOverviewResponseDto.ActionBreakdownDto.builder()
                            .actionType(row.getActionType())
                            .label(AdminAnalyticsOverviewSupport.labelForAction(row.getActionType()))
                            .count(row.getCnt() == null ? 0L : row.getCnt())
                            .build());
        }

        List<AdminAnalyticsOverviewResponseDto.EngagementMixDto> engagementMix =
                buildEngagementMix(breakdown);

        List<AdminAnalyticsOverviewResponseDto.TopEventDto> topEvents = new ArrayList<>();
        if (eventId == null) {
            List<AnalyticsLogRepository.AdminTopEventProjection> topEventRows =
                    analyticsLogRepository.findTopEventsByViewsForAdmin(
                            since30,
                            eventId,
                            boothId,
                            actionTypeParam,
                            memberId,
                            visitor,
                            actor,
                            AdminAnalyticsOverviewSupport.VIEW_ACTION_NAMES,
                            TOP_LIMIT);
            Map<Long, Event> eventMap = loadEvents(topEventRows);
            for (AnalyticsLogRepository.AdminTopEventProjection row : topEventRows) {
                if (row.getEventId() == null) {
                    continue;
                }
                Event event = eventMap.get(row.getEventId());
                topEvents.add(
                        AdminAnalyticsOverviewResponseDto.TopEventDto.builder()
                                .eventId(row.getEventId())
                                .eventTitle(event != null ? event.getTitle() : null)
                                .count(row.getCnt() == null ? 0L : row.getCnt())
                                .build());
            }
        }

        List<AdminAnalyticsOverviewResponseDto.TopBoothDto> topBoothsByViews =
                buildTopBooths(
                        analyticsLogRepository.findTopBoothsForAdmin(
                                since30,
                                eventId,
                                boothId,
                                actionTypeParam,
                                memberId,
                                visitor,
                                actor,
                                AdminAnalyticsOverviewSupport.VIEW_ACTION_NAMES,
                                TOP_LIMIT));

        List<AdminAnalyticsOverviewResponseDto.TopBoothDto> topBoothsByEngagement =
                buildTopBooths(
                        analyticsLogRepository.findTopBoothsForAdmin(
                                since30,
                                eventId,
                                boothId,
                                actionTypeParam,
                                memberId,
                                visitor,
                                actor,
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
                .dailyViewTrend(AdminAnalyticsOverviewSupport.buildDailyTrend(viewByDay30, 7))
                .dailyViewTrend30(AdminAnalyticsOverviewSupport.buildDailyTrend(viewByDay30, 30))
                .weeklyViewTrend(
                        AdminAnalyticsOverviewSupport.buildWeeklyTrend(
                                AdminAnalyticsOverviewSupport.countByWeekStart(viewByDay60), 4))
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
                .build();
    }

    private long countSingleAction(
            java.time.LocalDateTime since,
            Long eventId,
            Long boothId,
            String actionTypeParam,
            Long memberId,
            String visitor,
            String actor,
            String actionName) {
        return analyticsLogRepository.countLogsForAdminFilters(
                since, eventId, boothId, actionTypeParam, memberId, visitor, actor, List.of(actionName));
    }

    private List<AdminAnalyticsOverviewResponseDto.EngagementMixDto> buildEngagementMix(
            List<AdminAnalyticsOverviewResponseDto.ActionBreakdownDto> breakdown) {
        long views = 0L;
        long engagements = 0L;
        long boothOps = 0L;
        long members = 0L;
        long legacy = 0L;

        for (AdminAnalyticsOverviewResponseDto.ActionBreakdownDto row : breakdown) {
            String type = row.getActionType();
            long count = row.getCount();
            if (AdminAnalyticsOverviewSupport.VIEW_ACTION_NAMES.contains(type)) {
                views += count;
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
        addMixIfPositive(mix, "engagements", "참여(좋아요·댓글·링크)", engagements);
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

    private Map<Long, Event> loadEvents(List<AnalyticsLogRepository.AdminTopEventProjection> rows) {
        Set<Long> ids = new HashSet<>();
        for (AnalyticsLogRepository.AdminTopEventProjection row : rows) {
            if (row.getEventId() != null) {
                ids.add(row.getEventId());
            }
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        return eventRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Event::getId, Function.identity()));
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
                            .boothTitle(booth != null ? booth.getTitle() : null)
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

    private AdminAnalyticsLogItemDto toItemDto(AnalyticsLog log, Map<Long, String> memberNames) {
        Long memberId = log.getMemberId();
        return AdminAnalyticsLogItemDto.builder()
                .id(log.getId())
                .eventId(log.getEventId())
                .boothId(log.getBoothId())
                .actionType(log.getActionType())
                .memberId(memberId)
                .memberName(memberId == null ? null : memberNames.get(memberId))
                .visitorUuid(log.getVisitorUuid())
                .actorKey(log.getActorKey())
                .targetKey(log.getTargetKey())
                .createdAt(ApiDateTimeFormat.format(log.getCreatedAt()))
                .build();
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
