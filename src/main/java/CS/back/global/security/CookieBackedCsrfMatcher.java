package CS.back.global.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;

/**
 * 쿠키로 인증될 수 있는 상태 변경 요청에만 CSRF 토큰을 요구한다.
 * Authorization Bearer만 사용하는 비브라우저 클라이언트는 예외다.
 */
public final class CookieBackedCsrfMatcher implements RequestMatcher {

    static final String ACCESS_TOKEN_COOKIE = "accessToken";
    static final String REFRESH_TOKEN_COOKIE = "refreshToken";

    @Override
    public boolean matches(HttpServletRequest request) {
        if (!CsrfFilter.DEFAULT_CSRF_MATCHER.matches(request)) {
            return false;
        }
        return !isBearerWithoutAuthCookies(request);
    }

    private static boolean isBearerWithoutAuthCookies(HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authorization) || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return false;
        }
        if (!StringUtils.hasText(authorization.substring(7).trim())) {
            return false;
        }
        return !hasCookie(request, ACCESS_TOKEN_COOKIE) && !hasCookie(request, REFRESH_TOKEN_COOKIE);
    }

    private static boolean hasCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return false;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName()) && StringUtils.hasText(cookie.getValue())) {
                return true;
            }
        }
        return false;
    }
}
