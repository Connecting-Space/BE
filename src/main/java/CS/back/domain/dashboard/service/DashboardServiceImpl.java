package CS.back.domain.dashboard.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.dashboard.dto.BoothOperatorDashboardResponseDto;
import CS.back.domain.dashboard.dto.OrganizerDashboardResponseDto;
import CS.back.domain.event.repository.EventRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    @Override
    public OrganizerDashboardResponseDto getOrganizerDashboard(Long eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId);
        }

        long totalParticipantUsers =
                analyticsLogRepository.countDistinctActorsByEventAndActionTypes(eventId, VIEW_ACTIONS_WITH_NOTICE);
        long cooldownTotalVisitors = countEventCooldownViews(eventId);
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
                .build();
    }

    @Override
    public BoothOperatorDashboardResponseDto getBoothOperatorDashboard(Long boothId) {
        if (!boothRepository.existsById(boothId)) {
            throw new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId);
        }
        long uniqueViewUsers = analyticsLogRepository.countDistinctActorsByBoothAndActionType(
                boothId, AnalyticsActionType.BOOTH_VIEW);
        long cooldownTotalViewUsers = countBoothCooldownViews(boothId);
        long totalViews = analyticsLogRepository.countByBoothAndActionTypes(
                boothId, List.of(AnalyticsActionType.BOOTH_VIEW));
        long totalInteractions = analyticsLogRepository.countByBoothAndActionTypes(boothId, BOOTH_INTERACTION_ACTIONS);
        long imageClickOrExpandCount = analyticsLogRepository.countByBoothAndActionTypes(
                boothId, List.of(AnalyticsActionType.IMAGE_CLICK));
        long externalLinkClickCount = analyticsLogRepository.countByBoothAndActionTypes(
                boothId, List.of(AnalyticsActionType.EXTERNAL_LINK_CLICK));
        List<BoothOperatorDashboardResponseDto.LinkClickMetricDto> linkClickMetrics =
                analyticsLogRepository
                        .findLinkMetricsByBoothAndActionType(boothId, AnalyticsActionType.EXTERNAL_LINK_CLICK)
                        .stream()
                        .map(
                                row -> BoothOperatorDashboardResponseDto.LinkClickMetricDto.builder()
                                        .targetKey(row.getTargetKey())
                                        .value(row.getValue() == null ? 0L : row.getValue())
                                        .build())
                        .toList();
        List<AnalyticsLog> viewLogs = analyticsLogRepository.findLogsByBoothAndActionTypesOrderByCreatedAt(
                boothId, List.of(AnalyticsActionType.BOOTH_VIEW));
        List<AnalyticsLog> interactionLogs = analyticsLogRepository.findLogsByBoothAndActionTypesOrderByCreatedAt(
                boothId, BOOTH_INTERACTION_ACTIONS);
        List<BoothOperatorDashboardResponseDto.TrendPointDto> dailyViewTrend = buildDailyTrend(viewLogs, 7);
        List<BoothOperatorDashboardResponseDto.TrendPointDto> weeklyViewTrend = buildWeeklyTrend(viewLogs, 8);
        List<BoothOperatorDashboardResponseDto.TrendPointDto> dailyInteractionTrend = buildDailyTrend(interactionLogs, 7);
        List<BoothOperatorDashboardResponseDto.TrendPointDto> weeklyInteractionTrend =
                buildWeeklyTrend(interactionLogs, 8);

        return BoothOperatorDashboardResponseDto.builder()
                .boothId(boothId)
                .uniqueViewUsers(uniqueViewUsers)
                .cooldownTotalViewUsers(cooldownTotalViewUsers)
                .totalViews(totalViews)
                .totalInteractions(totalInteractions)
                .imageClickOrExpandCount(imageClickOrExpandCount)
                .externalLinkClickCount(externalLinkClickCount)
                .linkClickMetrics(linkClickMetrics)
                .dailyViewTrend(dailyViewTrend)
                .weeklyViewTrend(weeklyViewTrend)
                .dailyInteractionTrend(dailyInteractionTrend)
                .weeklyInteractionTrend(weeklyInteractionTrend)
                .build();
    }

    private List<BoothOperatorDashboardResponseDto.TrendPointDto> buildDailyTrend(List<AnalyticsLog> logs, int days) {
        LocalDate today = LocalDate.now();
        Map<LocalDate, Long> countByDay = new HashMap<>();
        for (AnalyticsLog log : logs) {
            if (log.getCreatedAt() == null) {
                continue;
            }
            LocalDate day = log.getCreatedAt().toLocalDate();
            countByDay.put(day, countByDay.getOrDefault(day, 0L) + 1L);
        }

        List<BoothOperatorDashboardResponseDto.TrendPointDto> points = new java.util.ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            points.add(BoothOperatorDashboardResponseDto.TrendPointDto.builder()
                    .label(day.format(DAY_LABEL_FORMATTER))
                    .value(countByDay.getOrDefault(day, 0L))
                    .build());
        }
        return points;
    }

    private List<BoothOperatorDashboardResponseDto.TrendPointDto> buildWeeklyTrend(List<AnalyticsLog> logs, int weeks) {
        LocalDate thisWeekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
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

        List<BoothOperatorDashboardResponseDto.TrendPointDto> points = new java.util.ArrayList<>();
        for (int i = weeks - 1; i >= 0; i--) {
            LocalDate weekStart = thisWeekStart.minusWeeks(i);
            LocalDate weekEnd = weekStart.plusDays(6);
            points.add(BoothOperatorDashboardResponseDto.TrendPointDto.builder()
                    .label(weekStart.format(DAY_LABEL_FORMATTER) + "~" + weekEnd.format(DAY_LABEL_FORMATTER))
                    .value(countByWeekStart.getOrDefault(weekStart, 0L))
                    .build());
        }
        return points;
    }

    private String resolveBoothName(Map<Long, Booth> boothMap, Long boothId) {
        Booth booth = boothMap.get(boothId);
        return booth == null ? null : booth.getName();
    }

    private List<Long> concatDistinct(List<Long> first, List<Long> second) {
        return java.util.stream.Stream.concat(first.stream(), second.stream()).distinct().toList();
    }

    private long countEventCooldownViews(Long eventId) {
        List<CS.back.domain.analytics.entity.AnalyticsLog> logs =
                analyticsLogRepository.findViewLogsByEventAndActionTypesOrderByCreatedAt(eventId, VIEW_ACTIONS_WITH_NOTICE);
        return countCooldown(logs);
    }

    private long countBoothCooldownViews(Long boothId) {
        List<CS.back.domain.analytics.entity.AnalyticsLog> logs =
                analyticsLogRepository.findViewLogsByBoothAndActionTypeOrderByCreatedAt(
                        boothId, AnalyticsActionType.BOOTH_VIEW);
        return countCooldown(logs);
    }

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
            }
        }
        return count;
    }

    private long resolveCooldownMinutes(AnalyticsActionType actionType) {
        if (actionType == AnalyticsActionType.BOOTH_VIEW) {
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
}
