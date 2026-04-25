package CS.back.domain.eventBookmark.controller;

import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.eventBookmark.dto.EventBookmarkResponseDto;
import CS.back.domain.eventBookmark.service.EventBookmarkService;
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
@RequestMapping("/api/event-bookmarks")
@RequiredArgsConstructor
public class EventBookmarkController {

    private final EventBookmarkService eventBookmarkService;

    @PostMapping("/{eventId}/bookmark")
    public ResponseEntity<ApiResponse<EventBookmarkResponseDto>> bookmarkEvent(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId) {
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, eventBookmarkService.createBookmark(memberId, eventId));
    }

    @DeleteMapping("/{eventId}/bookmark")
    public ResponseEntity<ApiResponse<EventBookmarkResponseDto>> unbookmarkEvent(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, eventBookmarkService.deleteBookmark(memberId, eventId));
    }

    @GetMapping("/{memberId}/bookmarked-events")
    public ResponseEntity<ApiResponse<Page<EventResponseDto>>> getBookmarkedEvents(
            @PathVariable Long memberId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) int size) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, eventBookmarkService.getBookmarkedEvents(memberId, page, size));
    }
}
