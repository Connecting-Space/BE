package CS.back.domain.rating.controller;

import CS.back.domain.rating.dto.AnonymousRatingRequestDto;
import CS.back.domain.rating.dto.AnonymousRatingResponseDto;
import CS.back.domain.rating.entity.AnonymousRating;
import CS.back.domain.rating.service.AnonymousRatingService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;

@RestController
@RequestMapping("/api/anon-ratings")
@RequiredArgsConstructor
public class AnonymousRatingController {

    private final AnonymousRatingService anonymousRatingService;

    private String extractVisitorId(HttpServletRequest req) {
        Cookie[] cookies = req.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if ("VISITOR_ID".equals(c.getName())) {
                String[] parts = c.getValue().split(":");
                if (parts.length == 2) return parts[0];
            }
        }
        return null;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AnonymousRatingResponseDto>> upsert(@RequestBody AnonymousRatingRequestDto dto, HttpServletRequest req) {
        String visitorId = extractVisitorId(req);
        AnonymousRating r = anonymousRatingService.upsertRating(dto, visitorId);
        AnonymousRatingResponseDto res = new AnonymousRatingResponseDto(r.getId(), r.getScore());
        return ApiResponse.toResponseEntity(SuccessCode.OK, res);
    }

    @DeleteMapping("/{type}/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable("type") String type, @PathVariable("id") Long id, HttpServletRequest req) {
        String visitorId = extractVisitorId(req);
        anonymousRatingService.deleteRating(type, id, visitorId);
        return ApiResponse.toResponseEntity(SuccessCode.RESOURCE_DELETED, null);
    }

    @GetMapping("/{type}/{id}")
    public ResponseEntity<ApiResponse<Double>> avg(@PathVariable("type") String type, @PathVariable("id") Long id) {
        double avg = anonymousRatingService.getAverageScore(type, id);
        return ApiResponse.toResponseEntity(SuccessCode.OK, avg);
    }

    @GetMapping("/{type}/{id}/me")
    public ResponseEntity<ApiResponse<Optional<AnonymousRatingResponseDto>>> myRating(@PathVariable("type") String type, @PathVariable("id") Long id, HttpServletRequest req) {
        String visitorId = extractVisitorId(req);
        Optional<AnonymousRating> opt = anonymousRatingService.findByVisitor(type, id, visitorId);
        Optional<AnonymousRatingResponseDto> dto = opt.map(r -> new AnonymousRatingResponseDto(r.getId(), r.getScore()));
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }
}
