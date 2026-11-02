package CS.back.global.config;

import CS.back.global.oauth.KakaoPromptOAuth2AuthorizationRequestResolver;
import CS.back.global.oauth.OAuth2LoginFailureHandler;
import CS.back.global.oauth.OAuth2LoginSuccessHandler;
import CS.back.global.security.CookieBackedCsrfMatcher;
import CS.back.global.security.JwtAuthenticationEntryPoint;
import CS.back.global.security.JwtTokenProvider;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@EnableMethodSecurity
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtTokenProvider jwtTokenProvider;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final OAuth2LoginSuccessHandler oauth2LoginSuccessHandler;
    private final OAuth2LoginFailureHandler oauth2LoginFailureHandler;
    private final CS.back.global.security.ratelimit.RateLimitFilter rateLimitFilter;

    @Value("${app.oauth2.enabled:true}")
    private boolean oauthEnabled;

    @Value("${app.cors.allowed-origins:}")
    private String configuredCorsOrigins;

    @Value("${auth.cookie.secure:true}")
    private boolean authCookieSecure;

    @Value("${auth.cookie.sameSite:None}")
    private String authCookieSameSite;

    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = new CookieCsrfTokenRepository();
        repository.setCookieHttpOnly(true);
        repository.setCookiePath("/");
        repository.setSecure(authCookieSecure);
        repository.setCookieCustomizer(builder -> builder
                .httpOnly(true)
                .secure(authCookieSecure)
                .sameSite(authCookieSameSite)
                .path("/"));
        return repository;
    }

    @Bean
    @ConditionalOnProperty(name = "app.oauth2.enabled", havingValue = "true", matchIfMissing = true)
    public OAuth2AuthorizationRequestResolver oauth2AuthorizationRequestResolver(
            ClientRegistrationRepository clientRegistrationRepository) {
        return new KakaoPromptOAuth2AuthorizationRequestResolver(clientRegistrationRepository);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            CsrfTokenRepository csrfTokenRepository,
            ObjectProvider<OAuth2AuthorizationRequestResolver> oauth2AuthorizationRequestResolverProvider) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(new XorCsrfTokenRequestAttributeHandler())
                        .requireCsrfProtectionMatcher(new CookieBackedCsrfMatcher()))
                .sessionManagement(session -> session
                        .sessionCreationPolicy(org.springframework.security.config.http.SessionCreationPolicy.STATELESS)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        .requestMatchers("/oauth2/**", "/login/oauth2/**").access((authentication, context) -> new org.springframework.security.authorization.AuthorizationDecision(oauthEnabled))
                        .requestMatchers("/api/auth/logout").authenticated()
                        .requestMatchers("/api/auth/refresh").permitAll()
                        .requestMatchers("/api/auth/social/complete-signup").permitAll()
                        .requestMatchers("/api/members/check-email").permitAll()
                        .requestMatchers("/api/members/signup").permitAll()
                        .requestMatchers("/api/members/admin/signup").permitAll()
                        .requestMatchers("/api/members/temp-password").permitAll()
                        .requestMatchers("/api/members/email-verification/send").permitAll()
                        .requestMatchers("/api/members/email-verification/verify").permitAll()
                        .requestMatchers("/api/auth/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                        .requestMatchers("/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/events/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/booths/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/events/*/roles/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/events/*/roles/member-lookup").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/events/*/roles").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/events/*/participation-requests/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/events/*/participation-requests").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/events/*/booth-slot-assignments/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/events/*/booth-slot-assignments").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/booth-slot-invites/preview").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/booth-claim-invites/preview").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/booth-co-owner-invites/preview").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/events/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/events/**").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/events/**").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/events/**").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/events/**").authenticated()
                        // -- -- // -- //
                        .requestMatchers(HttpMethod.GET, "/api/booths/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/booths/**").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/booths/**").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/booths/**").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/booths/**").authenticated()
                        // -- -- // -- //
                        .requestMatchers(HttpMethod.GET, "/api/boards/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/boards/**").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/boards/**").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/boards/**").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/boards/**").authenticated()
                        // -- -- // -- //
                        .requestMatchers(HttpMethod.GET, "/api/maps/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/maps/**").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/maps/**").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/maps/**").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/maps/**").authenticated()
                        // -- -- // -- //
                        .requestMatchers(HttpMethod.GET, "/api/comments/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/comments/**").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/comments/**").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/comments/**").authenticated()
                        // -- -- // -- //
                        .requestMatchers(HttpMethod.GET, "/api/booth-likes/liked").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/board-likes/liked").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/booth-likes/*/status").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/booth-likes/*/like").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/booth-likes/*/like").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/board-likes/*/status").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/board-likes/*/like").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/board-likes/*/like").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/event-likes/*/status").permitAll()
                        // -- -- // -- //
                        .requestMatchers(HttpMethod.POST, "/api/analytics/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/dashboard/**").authenticated()

                        .requestMatchers(
                                "/api/anon-likes/**",
                                "/api/anon-ratings/**"
                        ).permitAll()

                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                );
        if (oauthEnabled) {
            OAuth2AuthorizationRequestResolver resolver = oauth2AuthorizationRequestResolverProvider.getIfAvailable();
            if (resolver == null) {
                throw new IllegalStateException("OAuth2가 활성화됐지만 authorization request resolver가 없습니다.");
            }
            http.oauth2Login(oauth2 -> oauth2.authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(resolver))
                    .successHandler(oauth2LoginSuccessHandler).failureHandler(oauth2LoginFailureHandler));
        }
        http.addFilterBefore(new CS.back.global.security.JwtAuthenticationFilter(jwtTokenProvider), org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(rateLimitFilter, CS.back.global.security.JwtAuthenticationFilter.class);
        return http.build();
    }


    // CORS 설정 Bean
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(resolveAllowedOrigins());
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList(
                HttpHeaders.ACCEPT,
                HttpHeaders.ACCEPT_LANGUAGE,
                HttpHeaders.AUTHORIZATION,
                HttpHeaders.CONTENT_TYPE,
                "X-XSRF-TOKEN",
                "X-Visitor-Id"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    private List<String> resolveAllowedOrigins() {
        List<String> configured = configuredCorsOrigins == null || configuredCorsOrigins.isBlank()
                ? List.of(
                        "http://localhost:3000",
                        "http://localhost:8082",
                        "https://connecting-space.vercel.app",
                        "https://app.connecting-space-back.cloud",
                        "https://booster.io.kr",
                        "https://www.booster.io.kr")
                : Arrays.stream(configuredCorsOrigins.split(","))
                        .map(String::trim)
                        .filter(value -> !value.isEmpty())
                        .toList();
        List<String> exact = new ArrayList<>();
        for (String origin : configured) {
            if (origin.indexOf('*') >= 0) {
                throw new IllegalStateException("CORS origin must be an exact trusted frontend origin");
            }
            exact.add(origin);
        }
        return List.copyOf(exact);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();
    }
}
