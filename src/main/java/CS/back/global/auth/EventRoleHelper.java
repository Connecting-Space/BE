package CS.back.global.auth;

import CS.back.domain.event.service.EventRoleService;
import CS.back.domain.event.service.EventService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("eventRoleAuth")
@RequiredArgsConstructor
public class EventRoleHelper {

    private final EventRoleService eventRoleService;

    public boolean hasOrganizerRole(Long memberId, Long eventId) {
        return eventRoleService.hasOrganizerRole(memberId, eventId);
    }

    public boolean hasJudgeRole(Long memberId, Long eventId) {
        return eventRoleService.hasJudgeRole(memberId, eventId);
    }

    public boolean hasStaffRole(Long memberId, Long eventId) {
        return eventRoleService.hasStaffRole(memberId, eventId);
    }

    public boolean hasAnyRole(Long memberId, Long eventId) {
        return eventRoleService.hasAnyRole(memberId, eventId);
    }

}
