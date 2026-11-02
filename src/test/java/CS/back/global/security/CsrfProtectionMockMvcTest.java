package CS.back.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import CS.back.domain.auth.controller.AuthController;
import CS.back.domain.auth.dto.LoginResponseDto;
import CS.back.domain.auth.dto.LoginResult;
import CS.back.domain.auth.service.AuthService;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.event.controller.EventController;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.service.EventService;
import CS.back.domain.member.service.MemberService;
import CS.back.global.auth.AuthHelper;
import CS.back.global.config.SecurityConfig;
import CS.back.global.oauth.OAuth2LoginFailureHandler;
import CS.back.global.oauth.OAuth2LoginSuccessHandler;
import CS.back.global.security.ratelimit.RateLimitFilter;
import CS.back.global.security.ratelimit.RateLimitGuard;
import CS.back.global.security.ratelimit.RateLimitProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.data.mongo.MongoDataAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockMultipartHttpServletRequest;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(classes = CsrfProtectionMockMvcTest.TestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "app.oauth2.enabled=false",
        "auth.cookie.secure=true",
        "auth.cookie.sameSite=None",
        "app.cors.allowed-origins=https://connecting-space.vercel.app,http://localhost:3000"
})
class CsrfProtectionMockMvcTest {

    private static final String ALLOWED_ORIGIN = "https://connecting-space.vercel.app";
    private static final String EVENT_DATA = "{\"title\":\"QA Event\",\"role\":\"ADMIN\",\"memberId\":2}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private AnalyticsLogService analyticsLogService;

    @MockitoBean
    private MemberService memberService;

    @MockitoBean
    private RateLimitGuard rateLimitGuard;

    @MockitoBean
    private EventService eventService;

    @MockitoBean
    private OAuth2LoginSuccessHandler oauth2LoginSuccessHandler;

    @MockitoBean
    private OAuth2LoginFailureHandler oauth2LoginFailureHandler;

    @BeforeEach
    void stubCollaborators() {
        org.mockito.Mockito.reset(
                authService, analyticsLogService, memberService, rateLimitGuard, eventService);
        when(eventService.getAllEvents()).thenReturn(List.of());
    }

    @Test
    void csrfTokenCanBeInitializedBeforeLoginWithoutWrites() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")))
                .andReturn();

        IssuedCsrf csrf = readCsrf(result.getResponse());
        assertThat(csrf.token()).isNotBlank();
        assertThat(csrf.headerName()).isEqualTo("X-XSRF-TOKEN");
        assertThat(csrf.token()).isNotEqualTo(csrf.cookie().getValue());
        assertThat(csrf.cookie().isHttpOnly()).isTrue();
        assertThat(csrf.cookie().getSecure()).isTrue();
        assertThat(csrf.cookie().getPath()).isEqualTo("/");
        assertThat(csrf.cookie().getDomain()).isNull();
        assertThat(csrf.cookie().getAttribute("SameSite")).isEqualTo("None");
        assertThat(csrf.cookieHeader()).doesNotContain("Domain=");
        assertThat(result.getResponse().getContentAsString()).doesNotContain("accessToken", "refreshToken");
        assertThat(result.getRequest().getSession(false)).isNull();
        verifyNoInteractions(authService, analyticsLogService, eventService, memberService);
    }

    @Test
    void loginWithoutCsrfTokenDoesNotReachAuthentication() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.invalid\",\"password\":\"secret\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(authService, analyticsLogService);
    }

    @Test
    void loginWithWrongCsrfTokenDoesNotReachAuthentication() throws Exception {
        IssuedCsrf csrf = issueCsrf();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.invalid\",\"password\":\"secret\"}")
                        .cookie(csrf.cookie())
                        .header(csrf.headerName(), "forged-token"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(authService, analyticsLogService);
    }

    @Test
    void htmlFormCrossSitePostIsRejected() throws Exception {
        IssuedCsrf csrf = issueCsrf();
        Cookie accessCookie = new Cookie("accessToken", jwtTokenProvider.generateAccessToken(1L));

        mockMvc.perform(post("/api/events/create")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("eventData", EVENT_DATA)
                        .cookie(accessCookie, csrf.cookie())
                        .header(HttpHeaders.ORIGIN, "https://evil.example"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(eventService, authService, analyticsLogService);
    }

    @Test
    void validCsrfTokenReachesLoginAndRemainsValid() throws Exception {
        IssuedCsrf csrf = issueCsrf();
        when(authService.login(any())).thenReturn(new LoginResult(
                1L, "access-value", "refresh-value", new LoginResponseDto("user@example.invalid", "User", null)));
        when(authService.logout()).thenReturn("logged-out");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.invalid\",\"password\":\"secret\"}")
                        .cookie(csrf.cookie())
                        .header(csrf.headerName(), csrf.token()))
                .andExpect(status().isOk());
        verify(authService).login(any());

        Cookie accessCookie = new Cookie("accessToken", jwtTokenProvider.generateAccessToken(1L));
        MvcResult logout = mockMvc.perform(post("/api/auth/logout")
                        .cookie(accessCookie, csrf.cookie())
                        .header(csrf.headerName(), csrf.token()))
                .andExpect(status().isOk())
                .andReturn();
        verify(authService).logout();
        assertThat(logout.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(header -> assertThat(header).contains("XSRF-TOKEN=", "Max-Age=0"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.invalid\",\"password\":\"secret\"}")
                        .header(csrf.headerName(), csrf.token()))
                .andExpect(status().isForbidden());

        IssuedCsrf reissued = issueCsrf();
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.invalid\",\"password\":\"secret\"}")
                        .cookie(reissued.cookie())
                        .header(reissued.headerName(), reissued.token()))
                .andExpect(status().isOk());
        verify(authService, org.mockito.Mockito.times(2)).login(any());
    }

    @Test
    void refreshKeepsTheCsrfContract() throws Exception {
        IssuedCsrf csrf = issueCsrf();
        when(authService.refreshAccessToken(1L)).thenReturn("next-access");
        Cookie refreshCookie = new Cookie("refreshToken", jwtTokenProvider.generateRefreshToken(1L));

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(refreshCookie, csrf.cookie())
                        .header(csrf.headerName(), csrf.token()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(refreshCookie, csrf.cookie())
                        .header(csrf.headerName(), csrf.token()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isForbidden());
        verify(authService, org.mockito.Mockito.times(2)).refreshAccessToken(1L);
    }

    @Test
    void eventCreateRequiresCsrfAndSelfAuthentication() throws Exception {
        IssuedCsrf csrf = issueCsrf();
        when(eventService.createEvent(eq(1L), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(new EventResponseDto()));
        Cookie accessCookie = new Cookie("accessToken", jwtTokenProvider.generateAccessToken(1L));

        MvcResult created = mockMvc.perform(multipart("/api/events/create")
                        .file(new MockMultipartFile("eventData", "", MediaType.APPLICATION_JSON_VALUE, EVENT_DATA.getBytes()))
                        .cookie(accessCookie, csrf.cookie())
                        .header(csrf.headerName(), csrf.token()))
                .andExpect(status().isCreated())
                .andReturn();
        assertThat(created.getRequest().getContentType()).isEqualTo(MediaType.MULTIPART_FORM_DATA_VALUE);
        assertThat(((MockMultipartHttpServletRequest) created.getRequest()).getFile("eventData")).isNotNull();
        verify(eventService).createEvent(eq(1L), eq(EVENT_DATA), any());
        verify(memberService, never()).isAdmin(any());

        mockMvc.perform(multipart("/api/events/create")
                        .file(new MockMultipartFile("eventData", "", MediaType.APPLICATION_JSON_VALUE, EVENT_DATA.getBytes()))
                        .cookie(accessCookie, csrf.cookie()))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/events/create")
                        .file(new MockMultipartFile("eventData", "", MediaType.APPLICATION_JSON_VALUE, EVENT_DATA.getBytes()))
                        .cookie(accessCookie, csrf.cookie())
                        .header(csrf.headerName(), "forged-token"))
                .andExpect(status().isForbidden());
        verify(eventService, org.mockito.Mockito.times(1)).createEvent(any(), any(), any());
    }

    @Test
    void csrfTokenWithoutJwtDoesNotAuthorizeCreate() throws Exception {
        IssuedCsrf csrf = issueCsrf();

        mockMvc.perform(multipart("/api/events/create")
                        .file(new MockMultipartFile("eventData", "", MediaType.APPLICATION_JSON_VALUE, EVENT_DATA.getBytes()))
                        .cookie(csrf.cookie())
                        .header(csrf.headerName(), csrf.token()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(eventService);
    }

    @Test
    void tamperedAndExpiredJwtAreRejected() throws Exception {
        IssuedCsrf csrf = issueCsrf();
        String access = jwtTokenProvider.generateAccessToken(1L);
        String tampered = access.substring(0, access.length() - 2) + "aa";
        ReflectionTestUtils.setField(jwtTokenProvider, "accessTokenExpirationTime", -60_000L);
        String expired;
        try {
            expired = jwtTokenProvider.generateAccessToken(1L);
        } finally {
            ReflectionTestUtils.setField(jwtTokenProvider, "accessTokenExpirationTime", 3_600_000L);
        }

        mockMvc.perform(multipart("/api/events/create")
                        .file(new MockMultipartFile("eventData", "", MediaType.APPLICATION_JSON_VALUE, EVENT_DATA.getBytes()))
                        .cookie(new Cookie("accessToken", tampered), csrf.cookie())
                        .header(csrf.headerName(), csrf.token()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(multipart("/api/events/create")
                        .file(new MockMultipartFile("eventData", "", MediaType.APPLICATION_JSON_VALUE, EVENT_DATA.getBytes()))
                        .cookie(new Cookie("accessToken", expired), csrf.cookie())
                        .header(csrf.headerName(), csrf.token()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(eventService);
    }

    @Test
    void disallowedOriginCannotReadTheCsrfToken() throws Exception {
        mockMvc.perform(get("/api/auth/csrf").header(HttpHeaders.ORIGIN, "https://preview-app.vercel.app"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        verifyNoInteractions(authService, analyticsLogService, eventService);
    }

    @Test
    void allowedFrontendOriginCanReadTheCsrfToken() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf").header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN))
                .andReturn();

        assertThat(result.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isNotEqualTo("*");
        assertThat(readCsrf(result.getResponse()).token()).isNotBlank();
    }

    @Test
    void publicReadDoesNotRequireCsrf() throws Exception {
        mockMvc.perform(get("/api/events/all"))
                .andExpect(status().isOk());
        verify(eventService).getAllEvents();
    }

    @Test
    void bearerWithoutAccessCookieSkipsCsrfButCookieAuthenticationDoesNot() throws Exception {
        jakarta.servlet.ServletException thrown = org.junit.jupiter.api.Assertions.assertThrows(
                jakarta.servlet.ServletException.class,
                () -> mockMvc.perform(post("/api/auth/refresh").header(HttpHeaders.AUTHORIZATION, "Bearer header-only")));
        assertThat(thrown.getCause()).isInstanceOf(CS.back.global.exception.ApiException.class);

        Cookie accessCookie = new Cookie("accessToken", jwtTokenProvider.generateAccessToken(1L));
        mockMvc.perform(post("/api/auth/logout")
                        .cookie(accessCookie)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer header-and-cookie"))
                .andExpect(status().isForbidden());
        verify(authService, never()).logout();
    }

    @Test
    void rawCookieTokenIsRejectedAndAuthCookiesStayProtected() throws Exception {
        IssuedCsrf csrf = issueCsrf();
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.invalid\",\"password\":\"secret\"}")
                        .cookie(csrf.cookie())
                        .header(csrf.headerName(), csrf.cookie().getValue()))
                .andExpect(status().isForbidden());

        Cookie accessCookie = new Cookie("accessToken", jwtTokenProvider.generateAccessToken(1L));
        Cookie refreshCookie = new Cookie("refreshToken", jwtTokenProvider.generateRefreshToken(1L));
        mockMvc.perform(post("/api/auth/logout").cookie(accessCookie))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/refresh").cookie(accessCookie, refreshCookie))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(refreshCookie)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer header-and-refresh-cookie"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/logout")
                        .cookie(accessCookie, refreshCookie)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer header-and-both-cookies"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer "))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Basic abc"))
                .andExpect(status().isForbidden());

        verify(authService, never()).logout();
        verify(authService, never()).refreshAccessToken(any());
        verify(authService, never()).login(any());
    }

    @Test
    void qaProfilesDoNotDisableCsrfOrWidenOrigins() throws Exception {
        String e2e = new String(getClass().getResourceAsStream("/application-qa-e2e.yml").readAllBytes());
        String mutation = new String(getClass().getResourceAsStream("/application-qa-mutation.yml").readAllBytes());
        assertThat(e2e).doesNotContain("csrf").doesNotContain("*");
        assertThat(mutation).doesNotContain("csrf").doesNotContain("*");
        assertThat(SecurityConfig.class.getAnnotations())
                .noneMatch(annotation -> annotation.annotationType().getSimpleName().equals("Profile"));
    }

    private IssuedCsrf issueCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        return readCsrf(result.getResponse());
    }

    private IssuedCsrf readCsrf(MockHttpServletResponse response) throws Exception {
        JsonNode data = objectMapper.readTree(response.getContentAsString()).path("data");
        String setCookie = response.getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(value -> value.startsWith("XSRF-TOKEN="))
                .findFirst()
                .orElseThrow();
        Cookie cookie = response.getCookie("XSRF-TOKEN");
        if (cookie == null) {
            String cookieValue = setCookie.substring("XSRF-TOKEN=".length(), setCookie.indexOf(';'));
            cookie = new Cookie("XSRF-TOKEN", cookieValue);
        }
        return new IssuedCsrf(data.path("headerName").asText(), data.path("token").asText(), setCookie, cookie);
    }

    private record IssuedCsrf(String headerName, String token, String cookieHeader, Cookie cookie) {
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class,
            MongoAutoConfiguration.class,
            MongoDataAutoConfiguration.class,
            UserDetailsServiceAutoConfiguration.class
    })
    @EnableWebSecurity
    @Import({SecurityConfig.class, AuthHelper.class, AuthController.class, EventController.class})
    static class TestApplication {

        @Bean
        JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint() {
            return new JwtAuthenticationEntryPoint();
        }

        @Bean
        JwtTokenProvider jwtTokenProvider() {
            JwtTokenProvider provider = new JwtTokenProvider();
            ReflectionTestUtils.setField(provider, "secretKey", "csrf-test-secret-csrf-test-secret");
            ReflectionTestUtils.setField(provider, "accessTokenExpirationTime", 3_600_000L);
            ReflectionTestUtils.setField(provider, "refreshTokenExpirationTime", 604_800_000L);
            provider.init();
            return provider;
        }

        @Bean
        RateLimitFilter rateLimitFilter(ObjectMapper objectMapper) {
            RateLimitProperties properties = new RateLimitProperties();
            properties.setEnabled(false);
            return new RateLimitFilter(properties, org.mockito.Mockito.mock(RateLimitGuard.class), objectMapper);
        }
    }
}
