package CS.back.global.security.ratelimit;

import CS.back.global.exception.ApiException;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Pattern PARTICIPATION_PATTERN =
            Pattern.compile("^/api/events/(\\d+)/participation-requests$");
    private static final Pattern BOOTH_PRECREATE_PATTERN =
            Pattern.compile("^/api/booths/events/(\\d+)/precreate$");

    private final RateLimitProperties properties;
    private final RateLimitGuard rateLimitGuard;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!properties.isEnabled() || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String method = request.getMethod();
        String uri = request.getRequestURI();
        String clientIp = ClientIpResolver.resolve(request);
        Long memberId = resolveMemberId();

        try {
            applyRules(method, uri, clientIp, memberId);
        } catch (ApiException ex) {
            writeRateLimitResponse(response, ex);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private void applyRules(String method, String uri, String clientIp, Long memberId) {
        if ("POST".equals(method) && uri.startsWith("/api/analytics/")) {
            rateLimitGuard.assertAnalyticsAllowed(clientIp);
            return;
        }

        if ("POST".equals(method) && "/api/auth/refresh".equals(uri)) {
            rateLimitGuard.assertRefreshAllowed(clientIp);
            return;
        }

        if ("GET".equals(method) && isInvitePreview(uri)) {
            rateLimitGuard.assertInvitePreviewAllowed(clientIp);
            return;
        }

        if ("POST".equals(method) && isInviteClaim(uri)) {
            rateLimitGuard.assertInviteClaimAllowed(clientIp);
            return;
        }

        if ("GET".equals(method) && "/api/members/check-email".equals(uri)) {
            rateLimitGuard.assertCheckEmailAllowed(clientIp);
            return;
        }

        if ("POST".equals(method) && "/api/comments".equals(uri)) {
            rateLimitGuard.assertCommentCreateAllowed(memberId);
            return;
        }

        if (isLikeToggle(method, uri)) {
            rateLimitGuard.assertLikeToggleAllowed(memberId);
            return;
        }

        Matcher participationMatcher = PARTICIPATION_PATTERN.matcher(uri);
        if ("POST".equals(method) && participationMatcher.matches()) {
            Long eventId = Long.parseLong(participationMatcher.group(1));
            rateLimitGuard.assertParticipationRequestAllowed(memberId, eventId);
            return;
        }

        if ("POST".equals(method) && isInviteMint(uri)) {
            rateLimitGuard.assertInviteMintAllowed(memberId);
            return;
        }

        if ("POST".equals(method) && "/api/booths/inline-image/upload".equals(uri)) {
            rateLimitGuard.assertUploadAllowed(memberId);
            return;
        }

        if ("POST".equals(method) && "/api/booths/create".equals(uri)) {
            rateLimitGuard.assertWriteAllowed(memberId, "booth-create");
            return;
        }

        Matcher precreateMatcher = BOOTH_PRECREATE_PATTERN.matcher(uri);
        if ("POST".equals(method) && precreateMatcher.matches()) {
            rateLimitGuard.assertWriteAllowed(memberId, "booth-precreate");
            return;
        }

        if ("POST".equals(method) && "/api/events/create".equals(uri)) {
            rateLimitGuard.assertWriteAllowed(memberId, "event-create");
            return;
        }

        if ("POST".equals(method) && uri.startsWith("/api/booths/update/")) {
            rateLimitGuard.assertWriteAllowed(memberId, "booth-update");
            return;
        }

        Matcher eventUpdateMatcher = Pattern.compile("^/api/events/update/(\\d+)$").matcher(uri);
        if ("POST".equals(method) && eventUpdateMatcher.matches()) {
            rateLimitGuard.assertWriteAllowed(memberId, "event-update");
        }
    }

    private static boolean isInvitePreview(String uri) {
        return "/api/booth-claim-invites/preview".equals(uri)
                || "/api/booth-co-owner-invites/preview".equals(uri)
                || "/api/booth-slot-invites/preview".equals(uri);
    }

    private static boolean isInviteClaim(String uri) {
        return "/api/booth-claim-invites/claim".equals(uri)
                || "/api/booth-co-owner-invites/claim".equals(uri)
                || "/api/booth-slot-invites/claim".equals(uri);
    }

    private static boolean isInviteMint(String uri) {
        if ("/api/booths/co-owner-invites".equals(uri)) {
            return false;
        }
        Matcher eventClaim = Pattern.compile("^/api/events/(\\d+)/booth-claim-invites$").matcher(uri);
        if (eventClaim.matches()) {
            return true;
        }
        Matcher eventSlot = Pattern.compile("^/api/events/(\\d+)/booth-slot-invites$").matcher(uri);
        if (eventSlot.matches()) {
            return true;
        }
        return Pattern.compile("^/api/booths/(\\d+)/co-owner-invites$").matcher(uri).matches();
    }

    private static boolean isLikeToggle(String method, String uri) {
        if (!("POST".equals(method) || "DELETE".equals(method))) {
            return false;
        }
        return uri.matches("^/api/booth-likes/\\d+/like$")
                || uri.matches("^/api/event-likes/\\d+/like$")
                || uri.matches("^/api/board-likes/\\d+/like$");
    }

    private Long resolveMemberId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getPrincipal() == null) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof Long memberId) {
            return memberId;
        }
        return null;
    }

    private void writeRateLimitResponse(HttpServletResponse response, ApiException ex) throws IOException {
        ErrorCode errorCode = ex.getErrorCode();
        ApiResponse<Object> body = ApiResponse.onFailure(errorCode.getCode(), ex.getMessage(), ex.getData());
        response.setStatus(errorCode.getHttpStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
