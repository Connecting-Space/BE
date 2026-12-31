package CS.back.domain.booklet;

import CS.back.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/dashboard/events/{eventId}/booklet")
@PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
public class BookletController {
    private final BookletService service;

    @GetMapping
    public ApiResponse<BookletService.Detail> get(@AuthenticationPrincipal Long memberId, @PathVariable Long eventId) {
        return ApiResponse.onSuccess(service.get(eventId));
    }

    @PostMapping
    public ApiResponse<BookletDraft> save(@AuthenticationPrincipal Long memberId, @PathVariable Long eventId,
                                          @Valid @RequestBody BookletDraft draft) {
        return ApiResponse.onSuccess(service.save(eventId, draft));
    }
}
