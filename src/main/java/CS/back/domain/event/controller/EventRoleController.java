package CS.back.domain.event.controller;

import CS.back.domain.event.dto.EventMemberLookupDto;
import CS.back.domain.event.dto.EventRoleDto;
import CS.back.domain.event.service.EventRoleService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/events/{eventId}/roles")
@RequiredArgsConstructor
public class EventRoleController {

    private final EventRoleService eventRoleService;

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @PostMapping
    public ResponseEntity<ApiResponse<EventRoleDto>> assignRole(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @RequestParam Long targetMemberId,
            @RequestParam String role) {
        var er = eventRoleService.assignRole(operatorMemberId, eventId, targetMemberId, role);
        EventRoleDto dto =
                new EventRoleDto(
                        er.getMember().getId(),
                        er.getEvent().getId(),
                        er.getRole(),
                        er.getMember().getName());
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, dto);
    }

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @PutMapping
    public ResponseEntity<ApiResponse<EventRoleDto>> changeRole(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @RequestParam Long targetMemberId,
            @RequestParam String role) {
        var er = eventRoleService.changeRole(operatorMemberId, eventId, targetMemberId, role);
        EventRoleDto dto =
                new EventRoleDto(
                        er.getMember().getId(),
                        er.getEvent().getId(),
                        er.getRole(),
                        er.getMember().getName());
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @GetMapping("/member-lookup")
    public ResponseEntity<ApiResponse<EventMemberLookupDto>> lookupMemberForRoleManagement(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @RequestParam Long targetMemberId) {
        EventMemberLookupDto dto = eventRoleService.lookupMemberForRoleManagement(eventId, targetMemberId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @DeleteMapping("/{targetMemberId}")
    public ResponseEntity<ApiResponse<Void>> removeRole(
            @AuthenticationPrincipal Long operatorMemberId,
            @PathVariable Long eventId,
            @PathVariable Long targetMemberId) {
        eventRoleService.removeRole(operatorMemberId, eventId, targetMemberId);
        return ApiResponse.toResponseEntity(SuccessCode.RESOURCE_DELETED, null);
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<List<EventRoleDto>>> getMyRolesForEvent(
            @AuthenticationPrincipal Long memberId, @PathVariable Long eventId) {
        List<EventRoleDto> roles = eventRoleService.getMyRolesForEvent(memberId, eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, roles);
    }

    @PreAuthorize("@auth.isAdmin(#operatorMemberId) or @eventRoleAuth.hasOrganizerRole(#operatorMemberId, #eventId)")
    @GetMapping
    public ResponseEntity<ApiResponse<List<EventRoleDto>>> getRolesByEvent(
            @AuthenticationPrincipal Long operatorMemberId, @PathVariable Long eventId) {
        List<EventRoleDto> roles = eventRoleService.getRolesByEvent(eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, roles);
    }
}
