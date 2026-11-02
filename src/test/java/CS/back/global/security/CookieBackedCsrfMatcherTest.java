package CS.back.global.security;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class CookieBackedCsrfMatcherTest {
    private final CookieBackedCsrfMatcher matcher = new CookieBackedCsrfMatcher();

    @Test void safeMethodsDoNotRequireCsrf() {
        assertThat(matcher.matches(new MockHttpServletRequest("GET", "/api/events/all"))).isFalse();
    }

    @Test void unauthenticatedPostRequiresCsrfBeforeAuthorizationRules() {
        assertThat(matcher.matches(new MockHttpServletRequest("POST", "/api/auth/login"))).isTrue();
    }

    @Test void authenticatedBearerWithoutAuthCookiesUsesTheNormalCsrfExemption() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/events/create");
        request.addHeader("Authorization", "Bearer signed-access-token");
        assertThat(matcher.matches(request)).isFalse();
    }

    @Test void bearerWithAnAuthCookieStillRequiresCsrf() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/events/create");
        request.addHeader("Authorization", "Bearer signed-access-token");
        request.setCookies(new Cookie(CookieBackedCsrfMatcher.ACCESS_TOKEN_COOKIE, "cookie-token"));
        assertThat(matcher.matches(request)).isTrue();
    }
}
