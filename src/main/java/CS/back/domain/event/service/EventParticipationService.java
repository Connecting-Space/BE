package CS.back.domain.event.service;

import CS.back.domain.event.dto.ApproveBoothSlotRequestDto;
import CS.back.domain.event.dto.BoothSlotAssignmentResponseDto;
import CS.back.domain.event.dto.LinkBoothToSlotRequestDto;
import CS.back.domain.event.dto.LinkBoothToSlotResponseDto;
import CS.back.domain.event.dto.ParticipationRequestResponseDto;
import CS.back.domain.booth.dto.BoothResponseDto;
import java.util.List;
import java.util.Optional;

public interface EventParticipationService {

    ParticipationRequestResponseDto createParticipationRequest(Long memberId, Long eventId);

    /** 본인의 대기 중 승인 요청 (없으면 empty) */
    Optional<ParticipationRequestResponseDto> getMyPendingRequest(Long memberId, Long eventId);

    List<ParticipationRequestResponseDto> listPendingRequests(Long operatorMemberId, Long eventId);

    void withdrawOwnRequest(Long memberId, Long eventId);

    void dismissRequest(Long operatorMemberId, Long eventId, Long targetMemberId);

    void approveWithSlot(Long operatorMemberId, Long eventId, ApproveBoothSlotRequestDto dto);

    Optional<BoothSlotAssignmentResponseDto> getMySlotAssignment(Long memberId, Long eventId);

    List<BoothSlotAssignmentResponseDto> listSlotAssignments(Long operatorMemberId, Long eventId);

    LinkBoothToSlotResponseDto linkBoothToAssignedSlot(Long memberId, Long eventId, LinkBoothToSlotRequestDto dto);

    /** 주최자: 특정 슬롯에 이벤트 부스를 강제로 연결합니다. */
    LinkBoothToSlotResponseDto linkBoothToSlotForOrganizer(
            Long operatorMemberId, Long eventId, String slotId, LinkBoothToSlotRequestDto dto);

    /** 주최자: 배치도 슬롯에 연결된 부스를 해제하고 맵을 빈 부스로 되돌립니다. */
    void clearSlotLinkForOrganizer(Long operatorMemberId, Long eventId, String slotId);

    /**
     * 주최자: 슬롯에 남은 회원 배정·미사용 초대 토큰을 제거하고 맵을 빈 칸으로 맞춥니다.
     * 부스 연결이 이미 끊긴 상태({@code linkedBooth} 없음)에서만 호출합니다. 이후 새 초대 링크를 발급할 수 있습니다.
     */
    void resetSlotInviteReservationForOrganizer(Long operatorMemberId, Long eventId, String slotId);

    /**
     * 주최자가 해당 회원의 BOOTH_OWNER 역할을 제거(또는 다른 역할로 변경)한 뒤 호출합니다.
     * 승인 요청이 APPROVED로 남아 재신청이 막히지 않도록 정리하고, 부스 슬롯 배정·맵을 정리합니다.
     */
    void afterBoothOwnerRoleRemoved(Long eventId, Long targetMemberId);
}
