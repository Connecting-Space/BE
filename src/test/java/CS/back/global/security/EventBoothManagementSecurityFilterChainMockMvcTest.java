package CS.back.global.security;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.booth.controller.BoothController;
import CS.back.domain.booth.service.BoothService;
import CS.back.domain.event.controller.EventController;
import CS.back.domain.event.service.EventService;
import CS.back.domain.member.service.MemberService;
import CS.back.global.auth.AuthHelper;
import CS.back.global.config.SecurityConfig;
import CS.back.global.oauth.OAuth2LoginFailureHandler;
import CS.back.global.oauth.OAuth2LoginSuccessHandler;
import CS.back.global.security.ratelimit.RateLimitFilter;
import CS.back.global.security.ratelimit.RateLimitGuard;
import CS.back.global.security.ratelimit.RateLimitProperties;
import jakarta.servlet.http.Cookie;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.data.mongo.MongoDataAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.autoconfigure.security.oauth2.client.servlet.OAuth2ClientAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = EventBoothManagementSecurityFilterChainMockMvcTest.TestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "jwt.secret=security-filter-test-secret-security-filter-test",
        "auth.cookie.secure=true",
        "auth.cookie.sameSite=None"
})
class EventBoothManagementSecurityFilterChainMockMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private EventService eventService;

    @MockitoBean
    private BoothService boothService;

    @MockitoBean
    private AnalyticsLogService analyticsLogService;

    @MockitoBean
    private MemberService memberService;

    @MockitoBean
    private OAuth2LoginSuccessHandler oauth2LoginSuccessHandler;

    @MockitoBean
    private OAuth2LoginFailureHandler oauth2LoginFailureHandler;

    @MockitoBean
    private ClientRegistrationRepository clientRegistrationRepository;

    @BeforeEach
    void resetCollaborators() {
        reset(eventService, boothService, analyticsLogService, memberService);
    }

    @Test
    void anonymousManagementEndpointsAreRejectedByTheActualFilterChain() throws Exception {
        mockMvc.perform(get("/api/events/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized access. Please log in."));
        mockMvc.perform(get("/api/booths/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized access. Please log in."));

        verifyNoInteractions(eventService, boothService);
    }

    @Test
    void actualJwtFilterAuthenticatesTheCurrentPrincipalForBothManagementEndpoints() throws Exception {
        when(eventService.getEventsByMemberId(101L)).thenReturn(List.of());
        when(boothService.getByMemberId(101L)).thenReturn(List.of());
        Cookie accessToken = new Cookie("accessToken", jwtTokenProvider.generateAccessToken(101L));

        mockMvc.perform(get("/api/events/me").cookie(accessToken).param("memberId", "202"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/booths/me").cookie(accessToken).param("memberId", "202"))
                .andExpect(status().isOk());

        verify(eventService).getEventsByMemberId(101L);
        verify(boothService).getByMemberId(101L);
    }

    @Test
    void invalidJwtDoesNotReachManagementServices() throws Exception {
        mockMvc.perform(get("/api/events/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/booths/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(eventService, boothService);
    }

    @Test
    void publicListRemainsAnonymousAndAdminPathIsNotPublic() throws Exception {
        when(eventService.getAllEvents()).thenReturn(List.of());

        mockMvc.perform(get("/api/events/all"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/events/inactive"))
                .andExpect(status().isUnauthorized());

        verify(eventService).getAllEvents();
        verifyNoInteractions(boothService);
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class,
            MongoAutoConfiguration.class,
            MongoDataAutoConfiguration.class,
            UserDetailsServiceAutoConfiguration.class,
            OAuth2ClientAutoConfiguration.class
    })
    @EnableWebSecurity
    @Import({SecurityConfig.class, AuthHelper.class, EventController.class, BoothController.class})
    static class TestApplication {

        @Bean
        JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint() {
            return new JwtAuthenticationEntryPoint();
        }

        @Bean
        JwtTokenProvider jwtTokenProvider() {
            JwtTokenProvider provider = new JwtTokenProvider();
            ReflectionTestUtils.setField(provider, "secretKey", "security-filter-test-secret-security-filter-test");
            ReflectionTestUtils.setField(provider, "accessTokenExpirationTime", 3_600_000L);
            ReflectionTestUtils.setField(provider, "refreshTokenExpirationTime", 604_800_000L);
            provider.init();
            return provider;
        }

        @Bean
        RateLimitFilter rateLimitFilter() {
            RateLimitProperties properties = new RateLimitProperties();
            properties.setEnabled(false);
            return new RateLimitFilter(properties, mock(RateLimitGuard.class), new com.fasterxml.jackson.databind.ObjectMapper());
        }
    }
}
