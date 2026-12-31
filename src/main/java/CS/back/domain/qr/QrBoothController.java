package CS.back.domain.qr;

import CS.back.global.response.ApiResponse;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/dashboard")
public class QrBoothController {
    private final QrBoothService service;

    public record BookletRequest(List<Long> boothIds) {
        // Default numeric coercion would silently truncate 1.5 into a different, valid booth ID.
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        static BookletRequest fromJson(JsonNode body) {
            var array = body.path("boothIds");
            if (!array.isArray()) throw new IllegalArgumentException("수록할 부스 목록을 확인해 주세요.");
            var ids = new ArrayList<Long>();
            for (var id : array) {
                if (!id.isIntegralNumber() || !id.canConvertToLong()) {
                    throw new IllegalArgumentException("부스 ID 형식을 확인해 주세요.");
                }
                ids.add(id.longValue());
            }
            return new BookletRequest(ids);
        }
    }

    @PreAuthorize(QrController.ORGANIZER)
    @PostMapping("/events/{eventId}/qr/booklet")
    public ApiResponse<List<QrBoothService.Code>> issueBooklet(@AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId, @RequestBody BookletRequest request) {
        return ApiResponse.onSuccess(service.issueBooklet(eventId, request.boothIds()));
    }

    @PreAuthorize(QrController.ORGANIZER)
    @GetMapping("/events/{eventId}/qr/report")
    public ApiResponse<QrBoothService.Report> report(@AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return ApiResponse.onSuccess(service.report(eventId, from, to));
    }

    @PreAuthorize(QrController.ORGANIZER)
    @PostMapping("/events/{eventId}/qr/booths")
    public ApiResponse<List<QrBoothService.Code>> issueAll(@AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId) {
        return ApiResponse.onSuccess(service.issue(eventId, null));
    }

    @PreAuthorize(QrController.ORGANIZER)
    @PostMapping("/events/{eventId}/qr/booths/{boothId}")
    public ApiResponse<QrBoothService.Code> issue(@AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId, @PathVariable Long boothId) {
        return ApiResponse.onSuccess(service.issue(eventId, boothId).getFirst());
    }
}
