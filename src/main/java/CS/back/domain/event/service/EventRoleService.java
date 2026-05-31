package CS.back.domain.event.service;

import CS.back.domain.event.dto.EventMemberLookupDto;
import CS.back.domain.event.dto.EventRoleDto;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleId;
import java.util.List;

public interface EventRoleService {
    EventRole assignRole(Long operatorMemberId, Long eventId, Long targetMemberId, String role);
    EventRole changeRole(Long operatorMemberId, Long eventId, Long targetMemberId, String role);
    void removeRole(Long operatorMemberId, Long eventId, Long targetMemberId);
    List<EventRoleDto> getRolesByEvent(Long eventId);
    List<EventRoleDto> getMyRolesForEvent(Long memberId, Long eventId);
    List<EventRoleDto> getRolesByMember(Long memberId);
    EventMemberLookupDto lookupMemberForRoleManagement(Long eventId, Long targetMemberId);
    boolean hasOrganizerRole(Long memberId, Long eventId);
    boolean hasJudgeRole(Long memberId, Long eventId);
    boolean hasStaffRole(Long memberId, Long eventId);
    boolean hasAnyRole(Long memberId, Long eventId);
    boolean hasBoothOwnerRole(Long memberId, Long eventId);
}
