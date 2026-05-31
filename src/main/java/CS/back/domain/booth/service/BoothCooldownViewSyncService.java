package CS.back.domain.booth.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.booth.dto.BoothPublicListItemDto;
import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.dashboard.service.DashboardService;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 부스 목록·상세의 {@code cooldownViewCount}를 운영 대시보드 「총 방문자 수」와 동일한 analytics 세션 집계로 맞춥니다.
 * DB 컬럼이 0이지만 BOOTH_VIEW 로그가 있으면 1회 집계 후 컬럼에 저장(write-through)합니다.
 */
@Service
@RequiredArgsConstructor
public class BoothCooldownViewSyncService {

    private final AnalyticsLogRepository analyticsLogRepository;
    private final DashboardService dashboardService;
    private final BoothRepository boothRepository;

    @Transactional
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
        applyCountsToPublicList(items, sessionCounts, new HashSet<>(boothIds));
    }

    @Transactional
    public long resolveCooldownViewCountForBooth(Long boothId, Long storedCount) {
        if (boothId == null) {
            return 0L;
        }
        if (storedCount != null && storedCount > 0) {
            return storedCount;
        }
        if (!hasViewLogs(boothId)) {
            return storedCount != null ? storedCount : 0L;
        }
        long computed = dashboardService.countCooldownAppliedBoothViews(boothId);
        boothRepository.setCooldownViewCount(boothId, computed);
        return computed;
    }

    @Transactional
    public void enrichBoothResponseDto(BoothResponseDto dto) {
        if (dto == null || dto.getId() == null) {
            return;
        }
        long count = resolveCooldownViewCountForBooth(dto.getId(), dto.getCooldownViewCount());
        dto.setCooldownViewCount(count);
    }

    private boolean hasViewLogs(Long boothId) {
        return !analyticsLogRepository
                .findBoothIdsWithViewLogsAmong(List.of(boothId), AnalyticsActionType.BOOTH_VIEW)
                .isEmpty();
    }

    private void applyCountsToPublicList(
            List<BoothPublicListItemDto> items, Map<Long, Long> sessionCounts, Set<Long> syncedIds) {
        for (BoothPublicListItemDto item : items) {
            if (item.getId() == null || !syncedIds.contains(item.getId())) {
                continue;
            }
            long count = sessionCounts.getOrDefault(item.getId(), 0L);
            item.setCooldownViewCount(count);
            boothRepository.setCooldownViewCount(item.getId(), count);
        }
    }
}
