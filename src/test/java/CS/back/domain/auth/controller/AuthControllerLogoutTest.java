package CS.back.domain.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.auth.service.AuthService;
import CS.back.domain.member.service.MemberService;
import CS.back.global.security.JwtTokenProvider;
import CS.back.global.security.ratelimit.RateLimitGuard;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.DeferredCsrfToken;
import org.springframework.test.util.ReflectionTestUtils;

class AuthControllerLogoutTest {

    @Test
    void csrfEndpointForcesDeferredTokenCreationSoTheCookieCanBeSaved() {
        CsrfTokenRepository csrfTokenRepository = mock(CsrfTokenRepository.class);
        DeferredCsrfToken deferredToken = mock(DeferredCsrfToken.class);
        CsrfToken csrfToken = mock(CsrfToken.class);
        AuthController controller = new AuthController(
                mock(AuthService.class),
                mock(AnalyticsLogService.class),
                mock(JwtTokenProvider.class),
                mock(MemberService.class),
                mock(RateLimitGuard.class),
                csrfTokenRepository);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/csrf");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(csrfTokenRepository.loadDeferredToken(same(request), same(response))).thenReturn(deferredToken);
        when(deferredToken.get()).thenReturn(csrfToken);
        when(csrfToken.getHeaderName()).thenReturn("X-XSRF-TOKEN");
        when(csrfToken.getToken()).thenReturn("csrf-token");

        var result = controller.csrf(request, response);

        assertThat(result.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(result.getBody().getData().token()).isEqualTo("csrf-token");
        verify(deferredToken).get();
    }

    @Test
    void logoutWithoutAuthenticationStillExpiresAllAuthenticationCookies() {
        AuthService authService = mock(AuthService.class);
        AnalyticsLogService analyticsLogService = mock(AnalyticsLogService.class);
        CsrfTokenRepository csrfTokenRepository = mock(CsrfTokenRepository.class);
        AuthController controller = new AuthController(
                authService,
                analyticsLogService,
                mock(JwtTokenProvider.class),
                mock(MemberService.class),
                mock(RateLimitGuard.class),
                csrfTokenRepository);
        ReflectionTestUtils.setField(controller, "authCookieSecure", true);
        ReflectionTestUtils.setField(controller, "authCookieSameSite", "None");
        ReflectionTestUtils.setField(controller, "authCookiePath", "/");

        when(authService.logout()).thenReturn("로그아웃이 완료되었습니다.");
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/logout");
        MockHttpServletResponse response = new MockHttpServletResponse();

        var result = controller.logout(null, request, response);

        assertThat(result.getStatusCode().is2xxSuccessful()).isTrue();
        List<String> cookies = response.getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(cookies).anyMatch(value -> value.startsWith("accessToken=") && value.contains("Max-Age=0"));
        assertThat(cookies).anyMatch(value -> value.startsWith("refreshToken=") && value.contains("Max-Age=0"));
        verify(csrfTokenRepository).saveToken(same(null), same(request), same(response));
    }
}
