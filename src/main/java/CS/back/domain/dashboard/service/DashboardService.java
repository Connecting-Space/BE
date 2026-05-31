package CS.back.domain.dashboard.service;

import CS.back.domain.dashboard.dto.BoothOperatorDashboardResponseDto;
import CS.back.domain.dashboard.dto.OrganizerDashboardResponseDto;
import java.util.Collection;
import java.util.Map;

public interface DashboardService {
    OrganizerDashboardResponseDto getOrganizerDashboard(Long eventId);
    BoothOperatorDashboardResponseDto getBoothOperatorDashboard(Long boothId);

    /**
     * 이벤트 대시보드 「총 방문자 수」와 동일 기준 — actor 세션 기반(30분 무활동 시 새 세션)
     * (EVENT_VIEW, BOOTH_VIEW, BOARD_VIEW를 같은 방문 세션으로 묶어 중복 카운트를 방지)
     */
    long countCooldownAppliedEventViews(Long eventId);

    /** 이벤트 ID별 EVENT/BOOTH/BOARD 조회 세션 수 일괄 집계(쿼리 1회) */
    Map<Long, Long> countCooldownAppliedEventViewsByEventIds(Collection<Long> eventIds);

    /** 부스 운영자 대시보드 「총 방문자 수」와 동일 기준 — BOOTH_VIEW actor 세션 기반(30min) */
    long countCooldownAppliedBoothViews(Long boothId);

    /** 이벤트 부스 목록 — 부스 ID별 BOOTH_VIEW 세션 수 일괄 집계(쿼리 1회) */
    Map<Long, Long> countCooldownAppliedBoothViewsByBoothIds(Collection<Long> boothIds);
}
