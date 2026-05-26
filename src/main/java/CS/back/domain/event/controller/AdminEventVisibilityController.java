package CS.back.domain.event.controller;

import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.service.EventService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/events")
@RequiredArgsConstructor
public class AdminEventVisibilityController {

    private final EventService eventService;

    @GetMapping("/inactive")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<ApiResponse<List<EventResponseDto>>> getInactiveEvents(
            @AuthenticationPrincipal Long memberId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, eventService.getInactiveEventsForAdmin());
    }

    @PatchMapping("/{eventId}/visibility")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<ApiResponse<EventResponseDto>> updateVisibility(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @Valid @RequestBody EventVisibilityUpdateRequest request) {
        EventResponseDto dto = eventService.setEventPublic(eventId, request.getIsPublic());
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    @Getter
    @Setter
    public static class EventVisibilityUpdateRequest {
        @NotNull
        private Boolean isPublic;
    }
}
