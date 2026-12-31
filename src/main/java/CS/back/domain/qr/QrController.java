package CS.back.domain.qr;

import CS.back.global.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class QrController {
    static final String ORGANIZER =
            "@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)";
    private final QrService service;
    private final QrPositionService positions;

    public record CreateRequest(String label) {}
    public record ActionRequest(@NotNull UUID token, @NotNull @Positive Long boothId, @NotNull QrActionType type) {}

    @PreAuthorize(ORGANIZER)
    @PostMapping("/api/dashboard/events/{eventId}/qr")
    public ApiResponse<QrService.Row> create(@AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId, @RequestBody CreateRequest request) {
        return ApiResponse.onSuccess(service.create(eventId, request.label()));
    }

    @PreAuthorize(ORGANIZER)
    @GetMapping("/api/dashboard/events/{eventId}/qr")
    public ApiResponse<List<QrService.Row>> report(@AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return ApiResponse.onSuccess(service.report(eventId, from, to));
    }

    @PreAuthorize(ORGANIZER)
    @PatchMapping("/api/dashboard/events/{eventId}/qr/{code}/position")
    public ApiResponse<QrPositionService.Point> place(@AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId, @PathVariable UUID code, @RequestBody QrPositionService.Point point) {
        return ApiResponse.onSuccess(positions.place(eventId, code.toString(), point));
    }

    @PreAuthorize(ORGANIZER)
    @DeleteMapping("/api/dashboard/events/{eventId}/qr/{code}/position")
    public ApiResponse<Void> clear(@AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId, @PathVariable UUID code) {
        positions.clear(eventId, code.toString());
        return ApiResponse.onSuccess(null);
    }

    @PostMapping("/api/analytics/events/{eventId}/qr/{code}")
    public ApiResponse<QrService.Visit> visit(@PathVariable Long eventId, @PathVariable UUID code,
            @CookieValue(name = "VISITOR_ID", required = false) String cookie) {
        return ApiResponse.onSuccess(service.record(eventId, code.toString(), service.verifiedVisitor(cookie)));
    }

    @PostMapping("/api/analytics/events/{eventId}/qr/actions")
    public ApiResponse<Void> action(@PathVariable Long eventId, @Valid @RequestBody ActionRequest request,
            @CookieValue(name = "VISITOR_ID", required = false) String cookie) {
        service.recordAction(eventId, request.token().toString(), service.verifiedVisitor(cookie),
                request.boothId(), request.type());
        return ApiResponse.onSuccess(null);
    }
}
