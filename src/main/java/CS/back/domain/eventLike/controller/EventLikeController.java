package CS.back.domain.eventLike.controller;

import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.eventLike.dto.EventLikeResponseDto;
import CS.back.domain.eventLike.dto.EventLikeStatusDto;
import CS.back.domain.eventLike.service.EventLikeService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/event-likes")
@RequiredArgsConstructor
public class EventLikeController {

    private final EventLikeService eventLikeService;

    @GetMapping("/{eventId}/status")
    public ResponseEntity<ApiResponse<EventLikeStatusDto>> status(
            @AuthenticationPrincipal Long memberId, @PathVariable Long eventId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, eventLikeService.getStatus(memberId, eventId));
    }

    @PostMapping("/{eventId}/like")
    public ResponseEntity<ApiResponse<EventLikeResponseDto>> likeEvent(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId) {
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, eventLikeService.createEventLike(memberId, eventId));
    }

    @DeleteMapping("/{eventId}/like")
    public ResponseEntity<ApiResponse<EventLikeResponseDto>> unlikeEvent(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, eventLikeService.deleteEventLike(memberId, eventId));
    }

    @GetMapping("/{memberId}/liked-events")
    public ResponseEntity<ApiResponse<Page<EventResponseDto>>> getLikedEvents(
            @PathVariable Long memberId,
            @RequestParam(defaultValue = "0")@Min(0) int page,
            @RequestParam(defaultValue = "10")@Min(1) int size) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, eventLikeService.getLikedEvents(memberId, page, size));
    }
}
