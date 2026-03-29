package CS.back.domain.schedule.controller;


import CS.back.domain.schedule.dto.EventScheduleRequestDto;
import CS.back.domain.schedule.dto.EventScheduleResponseDto;
import CS.back.domain.schedule.dto.ScheduleOrderUpdateRequestDto;
import CS.back.domain.schedule.service.EventScheduleService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events/{eventId}/schedules")
@RequiredArgsConstructor
public class EventScheduleController {

    private final EventScheduleService eventScheduleService;

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @PostMapping
    public ResponseEntity<ApiResponse<EventScheduleResponseDto>> createEventSchedule(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestBody @Valid EventScheduleRequestDto requestDto) {
        EventScheduleResponseDto responseDto = eventScheduleService.createEventSchedule(eventId, requestDto);
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, responseDto);
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @PutMapping("/{scheduleId}")
    public ResponseEntity<ApiResponse<EventScheduleResponseDto>> updateEventSchedule(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @PathVariable Long scheduleId,
            @RequestBody @Valid EventScheduleRequestDto requestDto) {
        EventScheduleResponseDto responseDto = eventScheduleService.updateEventSchedule(eventId, scheduleId, requestDto);
        return ApiResponse.toResponseEntity(SuccessCode.OK, responseDto);
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @DeleteMapping("/{scheduleId}")
    public ResponseEntity<ApiResponse<Void>> deleteEventSchedule(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @PathVariable Long scheduleId) {
        eventScheduleService.deleteEventSchedule(eventId, scheduleId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @PutMapping("/order")
    public ResponseEntity<ApiResponse<Void>> reorderEventSchedules(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestBody @Valid ScheduleOrderUpdateRequestDto requestDto) {
        eventScheduleService.updateScheduleOrders(eventId, requestDto);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<EventScheduleResponseDto>>> getEventSchedules(
            @PathVariable Long eventId) {
        List<EventScheduleResponseDto> schedules = eventScheduleService.getEventSchedulesByEventId(eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, schedules);
    }
}
