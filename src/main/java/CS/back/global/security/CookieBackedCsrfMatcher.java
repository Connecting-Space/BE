package CS.back.global.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;

/**
 * 쿠키로 인증될 수 있는 요청은 CSRF를 요구한다.
 * Authorization Bearer만 있고 accessToken·refreshToken 쿠키가 모두 없을 때만 예외다.
 * 브라우저 폼은 Authorization을 넣을 수 없고, Refresh 쿠키가 있으면 예외가 아니다.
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
        String credentials = authorization.substring(7).trim();
        if (!StringUtils.hasText(credentials)) {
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
