package CS.back.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import CS.back.domain.member.service.MemberService;
import CS.back.global.auth.AuthHelper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import jakarta.servlet.FilterChain;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

class JwtAuthenticationFilterPrincipalTest {

    private JwtTokenProvider provider;
    private JwtAuthenticationFilter filter;
    private AuthHelper authHelper;

    @BeforeEach
    void setUp() {
        provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "secretKey", "event-auth-test-secret-event-auth");
        ReflectionTestUtils.setField(provider, "accessTokenExpirationTime", 3_600_000L);
        ReflectionTestUtils.setField(provider, "refreshTokenExpirationTime", 604_800_000L);
        provider.init();
        filter = new JwtAuthenticationFilter(provider);
        authHelper = new AuthHelper(mock(MemberService.class));
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validAccessTokenSetsLongPrincipalAndDoesNotAuthorizeAnotherMember() throws Exception {
        filter(bearer(provider.generateAccessToken(1L)));

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication.getPrincipal()).isEqualTo(1L);
        assertThat(authentication.getCredentials()).isNull();
        assertThat(authHelper.isAuthenticatedSelf(1L)).isTrue();
        assertThat(authHelper.isAuthenticatedSelf(2L)).isFalse();
    }

    @Test
    void invalidTokenDoesNotAuthenticate() throws Exception {
        filter(bearer("not-a-jwt"));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(authHelper.isAuthenticatedSelf(1L)).isFalse();
    }

    @Test
    void tamperedTokenDoesNotAuthenticate() throws Exception {
        String token = provider.generateAccessToken(1L);
        String tampered = token.substring(0, token.length() - 2) + "aa";

        filter(bearer(tampered));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(authHelper.isAuthenticatedSelf(1L)).isFalse();
    }

    @Test
    void expiredTokenDoesNotAuthenticate() throws Exception {
        ReflectionTestUtils.setField(provider, "accessTokenExpirationTime", -60_000L);
        String expired = provider.generateAccessToken(1L);

        filter(bearer(expired));

        assertThat(provider.validateToken(expired)).isFalse();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(authHelper.isAuthenticatedSelf(1L)).isFalse();
    }

    @Test
    void roleClaimDoesNotChangeTheTrustedMemberId() throws Exception {
        String token = Jwts.builder()
                .setSubject("1")
                .claim("role", "ADMIN")
                .claim("type", "ACCESS")
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60_000L))
                .signWith(signingKey(), SignatureAlgorithm.HS256)
                .compact();

        filter(bearer(token));

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication.getPrincipal()).isEqualTo(1L);
        assertThat(authentication.getAuthorities())
                .extracting(granted -> granted.getAuthority())
                .containsExactly("ROLE_ADMIN");
        assertThat(authHelper.isAuthenticatedSelf(1L)).isTrue();
        assertThat(authHelper.isAuthenticatedSelf(2L)).isFalse();
    }

    @Test
    void accessTokenCookieUsesTheSamePrincipal() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/events/create");
        request.setCookies(new jakarta.servlet.http.Cookie("accessToken", provider.generateAccessToken(1L)));

        filter.doFilter(request, new MockHttpServletResponse(), (FilterChain) (servletRequest, servletResponse) -> {
        });

        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal()).isEqualTo(1L);
        assertThat(authHelper.isAuthenticatedSelf(2L)).isFalse();
    }

    private void filter(String authorization) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/events/create");
        request.addHeader("Authorization", authorization);
        filter.doFilter(request, new MockHttpServletResponse(), (FilterChain) (servletRequest, servletResponse) -> {
        });
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private java.security.Key signingKey() {
        byte[] decodedKey = Base64.getEncoder().encode("event-auth-test-secret-event-auth".getBytes());
        return io.jsonwebtoken.security.Keys.hmacShaKeyFor(decodedKey);
    }
}
