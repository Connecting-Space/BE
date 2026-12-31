package CS.back.domain.boothRating;

import CS.back.domain.qr.QrService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@RequiredArgsConstructor
public class BoothRatingController {
    private final BoothRatingService service;
    private final QrService qr;

    @GetMapping({"/api/booths/{boothId}/ratings", "/api/booth-ratings/{boothId}"})
    public ResponseEntity<ApiResponse<List<RatingDto>>> list(@PathVariable Long boothId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, service.list(boothId));
    }

    @PostMapping("/api/booth-ratings/{boothId}")
    public ResponseEntity<ApiResponse<RatingDto>> create(@AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId, @RequestBody RatingRequest input,
            @CookieValue(name = "VISITOR_ID", required = false) String cookie) {
        var rating = service.create(memberId, boothId, input);
        // The primary write has committed. An unavailable analytics store must not
        // turn a saved rating into an error or prompt the user to submit it twice.
        if (input.visitToken() != null && cookie != null) {
            try {
                qr.recordRating(input.eventId(), boothId, rating.id(), input.visitToken(), cookie);
            } catch (RuntimeException ex) {
                log.warn("Could not attribute saved booth rating {}", rating.id(), ex);
            }
        }
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, rating);
    }
}
