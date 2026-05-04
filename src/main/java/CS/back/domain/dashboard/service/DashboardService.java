package CS.back.domain.dashboard.service;

import CS.back.domain.dashboard.dto.BoothOperatorDashboardResponseDto;
import CS.back.domain.dashboard.dto.OrganizerDashboardResponseDto;

public interface DashboardService {
    OrganizerDashboardResponseDto getOrganizerDashboard(Long eventId);
    BoothOperatorDashboardResponseDto getBoothOperatorDashboard(Long boothId);

    /**
     * 이벤트 대시보드 「총 방문자 수」와 동일 기준 — analytics 로그에 쿨다운을 적용한 조회 수
     * (EVENT_VIEW, BOOTH_VIEW, BOARD_VIEW)
     */
    long countCooldownAppliedEventViews(Long eventId);

    /** 부스 운영자 대시보드 「총 방문자 수」와 동일 기준 — BOOTH_VIEW 로그에 쿨다운 적용 */
    long countCooldownAppliedBoothViews(Long boothId);
}
