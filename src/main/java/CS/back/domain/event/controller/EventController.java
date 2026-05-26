package CS.back.domain.event.controller;

import static org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.service.EventService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;
    private final AnalyticsLogService analyticsLogService;

    @PreAuthorize("@auth.isAdmin(#memberId)")
    @PostMapping(value = "/create", consumes = MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<EventResponseDto>> createEvent(
            @AuthenticationPrincipal Long memberId,
            @RequestPart("eventData") String eventData,
            @RequestPart(value = "titleImage", required = false) List<MultipartFile> titleImageFiles)
            throws JsonProcessingException {
        EventResponseDto event = eventService.createEvent(memberId, eventData, titleImageFiles).join();
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, event);
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @PostMapping(value = "/update/{eventId}", consumes = MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<EventResponseDto>> updateEvent(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestPart("eventData") String eventData,
            @RequestPart(value = "titleImage", required = false) List<MultipartFile> titleImageFiles)
            throws JsonProcessingException {
        List<MultipartFile> files =
                titleImageFiles == null
                        ? List.of()
                        : titleImageFiles.stream().filter(f -> f != null && !f.isEmpty()).collect(Collectors.toList());
        EventResponseDto updated = eventService.updateEvent(memberId, eventId, eventData, files).join();
        return ApiResponse.toResponseEntity(SuccessCode.OK, updated);
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @DeleteMapping("/delete/{eventId}")
    public ResponseEntity<ApiResponse<Void>> deleteEvent(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId) {
        eventService.deleteEvent(memberId, eventId);
        return ApiResponse.toResponseEntity(SuccessCode.RESOURCE_DELETED, null);
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<List<EventResponseDto>>> getMyEvents(
            @AuthenticationPrincipal Long memberId) {
        List<EventResponseDto> events = eventService.getEventsByMemberId(memberId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, events);
    }

    @GetMapping("/all")
    public ResponseEntity<ApiResponse<List<EventResponseDto>>> getAllEvents() {
        List<EventResponseDto> events = eventService.getAllEvents();
        return ApiResponse.toResponseEntity(SuccessCode.OK, events);
    }

    @GetMapping("/{eventId}")
    public ResponseEntity<ApiResponse<EventResponseDto>> getEventById(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestParam(value = "source", required = false) String source,
            HttpServletRequest request) {
        EventResponseDto event = eventService.getEvent(eventId, memberId);
        if (!"dashboard".equalsIgnoreCase(source)) {
            boolean selfView =
                    memberId != null
                            && event.getHostId() != null
                            && event.getHostId().equals(memberId);
            if (!selfView) {
                analyticsLogService.track(
                        eventId,
                        null,
                        memberId,
                        analyticsLogService.resolveVisitorUuid(null, request),
                        AnalyticsActionType.EVENT_VIEW,
                        null,
                        request);
            }
        }
        return ApiResponse.toResponseEntity(SuccessCode.OK, event);
    }

    @GetMapping("/{eventId}/booths")
    public ResponseEntity<ApiResponse<List<BoothResponseDto>>> getBoothsForEvent(
            @PathVariable Long eventId) {
        List<BoothResponseDto> booths = eventService.getBoothsByEventId(eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, booths);
    }
}
