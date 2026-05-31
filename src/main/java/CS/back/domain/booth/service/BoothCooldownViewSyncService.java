package CS.back.domain.booth.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.booth.dto.BoothPublicListItemDto;
import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.dashboard.service.DashboardService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 부스 목록·상세의 {@code cooldownViewCount}를 운영 대시보드 「총 방문자 수」와 동일한 analytics 세션 집계로 맞춥니다.
 * GET(읽기) 경로에서는 DTO만 채우고, DB 저장은 {@link BoothCooldownViewCountWriter}가 별도 쓰기 트랜잭션에서 처리합니다.
 */
@Service
@RequiredArgsConstructor
public class BoothCooldownViewSyncService {

    private final AnalyticsLogRepository analyticsLogRepository;
    private final DashboardService dashboardService;
    private final BoothCooldownViewCountWriter cooldownViewCountWriter;

    /** GET /api/events/{id}/booths — 조회수 집계(읽기). 저장 실패해도 목록 응답은 성공 */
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
        Set<Long> syncedIds = new HashSet<>(boothIds);
        Map<Long, Long> toPersist = new HashMap<>();
        applyCountsToPublicList(items, sessionCounts, syncedIds, toPersist);
        cooldownViewCountWriter.persistCountsSafely(toPersist);
    }

    public void enrichBoothResponseDto(BoothResponseDto dto) {
        if (dto == null || dto.getId() == null) {
            return;
        }
        Long stored = dto.getCooldownViewCount();
        long count = resolveCooldownViewCount(dto.getId(), stored);
        dto.setCooldownViewCount(count);
        if (count > 0 && (stored == null || stored == 0)) {
            cooldownViewCountWriter.persistCountSafely(dto.getId(), count);
        }
    }

    private long resolveCooldownViewCount(Long boothId, Long storedCount) {
        if (boothId == null) {
            return 0L;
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
            Set<Long> syncedIds,
            Map<Long, Long> toPersist) {
        for (BoothPublicListItemDto item : items) {
            if (item.getId() == null || !syncedIds.contains(item.getId())) {
                continue;
            }
            long count = sessionCounts.getOrDefault(item.getId(), 0L);
            item.setCooldownViewCount(count);
            toPersist.put(item.getId(), count);
        }
    }
}
