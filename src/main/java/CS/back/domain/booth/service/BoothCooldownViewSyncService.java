package CS.back.domain.booth.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.booth.dto.BoothPublicListItemDto;
import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.dashboard.service.DashboardService;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 부스 목록·상세의 {@code cooldownViewCount}를 운영 대시보드 「총 방문자 수」와 동일한 analytics 세션 집계로 맞춥니다.
 * GET 응답은 읽기 전용 — 컬럼 저장은 {@link BoothCooldownViewSyncScheduler} 배치 job이 담당합니다.
 */
@Service
@RequiredArgsConstructor
public class BoothCooldownViewSyncService {

    private final AnalyticsLogRepository analyticsLogRepository;
    private final DashboardService dashboardService;

    /** GET /api/events/{id}/booths — 저장된 컬럼 또는 analytics 집계로 응답만 채움 */
    public void enrichPublicListItems(List<BoothPublicListItemDto> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        List<Long> candidates = new ArrayList<>();
        for (BoothPublicListItemDto item : items) {
            if (item.getId() == null) {
                continue;
            }
            Long stored = item.getCooldownViewCount();
            if (Boolean.TRUE.equals(item.getCooldownViewCountBackfilled())) {
                continue;
            }
            if (stored != null && stored > 0) {
                continue;
            }
            candidates.add(item.getId());
        }
        if (candidates.isEmpty()) {
            return;
        }
        List<Long> boothIds =
                analyticsLogRepository.findBoothIdsWithViewLogsAmong(
                        candidates, AnalyticsActionType.BOOTH_VIEW);
        if (boothIds.isEmpty()) {
            return;
        }
        Map<Long, Long> sessionCounts = dashboardService.countCooldownAppliedBoothViewsByBoothIds(boothIds);
        Set<Long> syncedIds = new HashSet<>(boothIds);
        applyCountsToPublicList(items, sessionCounts, syncedIds);
    }

    public void enrichBoothResponseDto(BoothResponseDto dto) {
        if (dto == null || dto.getId() == null) {
            return;
        }
        dto.setCooldownViewCount(resolveCooldownViewCount(
            dto.getId(), dto.getCooldownViewCount(), dto.getCooldownViewCountBackfilled()));
    }

    private long resolveCooldownViewCount(Long boothId, Long storedCount, Boolean backfilled) {
        if (boothId == null) {
            return 0L;
        }
        if (Boolean.TRUE.equals(backfilled)) {
            return storedCount != null ? storedCount : 0L;
        }
        if (storedCount != null && storedCount > 0) {
            return storedCount;
        }
        if (!hasViewLogs(boothId)) {
            return storedCount != null ? storedCount : 0L;
        }
        return dashboardService.countCooldownAppliedBoothViews(boothId);
    }

    private boolean hasViewLogs(Long boothId) {
        return !analyticsLogRepository
                .findBoothIdsWithViewLogsAmong(List.of(boothId), AnalyticsActionType.BOOTH_VIEW)
                .isEmpty();
    }

    private void applyCountsToPublicList(
            List<BoothPublicListItemDto> items,
            Map<Long, Long> sessionCounts,
            Set<Long> syncedIds) {
        for (BoothPublicListItemDto item : items) {
            if (item.getId() == null || !syncedIds.contains(item.getId())) {
                continue;
            }
            long count = sessionCounts.getOrDefault(item.getId(), 0L);
            item.setCooldownViewCount(count);
        }
    }
}
