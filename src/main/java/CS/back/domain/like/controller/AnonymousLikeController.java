package CS.back.domain.like.controller;
import CS.back.domain.like.service.AnonymousLikeService;
import CS.back.global.entity.TargetType;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/anon-likes")
@RequiredArgsConstructor
public class AnonymousLikeController {

    private final AnonymousLikeService anonymousLikeService;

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

    @PostMapping("/{type}/{id}")
    public ResponseEntity<ApiResponse<Boolean>> like(@PathVariable("type") String type, @PathVariable("id") Long id, HttpServletRequest req) {
        TargetType t = TargetType.valueOf(type.toUpperCase());
        String visitorId = extractVisitorId(req);
        boolean res = anonymousLikeService.like(t, id, visitorId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, res);
    }

    @DeleteMapping("/{type}/{id}")
    public ResponseEntity<ApiResponse<Boolean>> unlike(@PathVariable("type") String type, @PathVariable("id") Long id, HttpServletRequest req) {
        TargetType t = TargetType.valueOf(type.toUpperCase());
        String visitorId = extractVisitorId(req);
        boolean res = anonymousLikeService.unlike(t, id, visitorId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, res);
    }

    @GetMapping("/{type}/{id}")
    public ResponseEntity<ApiResponse<Long>> count(@PathVariable("type") String type, @PathVariable("id") Long id) {
        TargetType t = TargetType.valueOf(type.toUpperCase());
        long cnt = anonymousLikeService.countLikes(t, id);
        return ApiResponse.toResponseEntity(SuccessCode.OK, cnt);
    }
}
