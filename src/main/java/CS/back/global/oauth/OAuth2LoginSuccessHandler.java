package CS.back.global.oauth;

import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.member.entity.Member;
import CS.back.global.exception.ApiException;
import CS.back.global.security.JwtTokenProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class OAuth2LoginSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final JwtTokenProvider jwtTokenProvider;
    private final SocialOAuthService socialOAuthService;
    private final AnalyticsLogService analyticsLogService;

    @Value("${auth.cookie.secure:true}")
    private boolean authCookieSecure;

    @Value("${auth.cookie.sameSite:None}")
    private String authCookieSameSite;

    @Value("${auth.cookie.path:/}")
    private String authCookiePath;

    @Value("${auth.cookie.access-max-age:3600}")
    private long authCookieAccessMaxAge;

    @Value("${auth.cookie.refresh-max-age:604800}")
    private long authCookieRefreshMaxAge;

    @Value("${app.oauth2.frontend-redirect-url:http://localhost:3000/oauth/callback}")
    private String oauth2FrontendRedirectUrl;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException {
        if (!(authentication instanceof OAuth2AuthenticationToken oauthToken)) {
            getRedirectStrategy().sendRedirect(request, response, errorRedirect("invalid_auth"));
            return;
        }

        OAuth2User oauth2User = oauthToken.getPrincipal();
        String registrationId = oauthToken.getAuthorizedClientRegistrationId();

        try {
            OAuth2UserProfile profile = OAuth2AttributeMapper.map(registrationId, oauth2User);
            var existing = socialOAuthService.findExistingSocialMember(profile);

            if (existing.isPresent()) {
                Member member = existing.get();
                String visitorUuid = analyticsLogService.resolveVisitorUuid(null, request);
                analyticsLogService.mergeAnonymousVisitorToMember(member.getId(), visitorUuid);

                String access = jwtTokenProvider.generateAccessToken(member.getId());
                String refresh = jwtTokenProvider.generateRefreshToken(member.getId());

                response.addHeader(HttpHeaders.SET_COOKIE, buildAccessCookie(access).toString());
                response.addHeader(HttpHeaders.SET_COOKIE, buildRefreshCookie(refresh).toString());
                response.addHeader(HttpHeaders.SET_COOKIE, clearSocialSignupCookie().toString());

                String email = URLEncoder.encode(member.getEmail(), StandardCharsets.UTF_8);
                String name = URLEncoder.encode(member.getName(), StandardCharsets.UTF_8);
                String profileImageUrlPart = "";
                String pic = member.getProfileImageUrl();
                if (pic != null && !pic.isEmpty()) {
                    profileImageUrlPart = "&profileImageUrl=" + URLEncoder.encode(pic, StandardCharsets.UTF_8);
                }
                String target = oauth2FrontendRedirectUrl;
                String sep = target.contains("?") ? "&" : "?";
                target = target + sep + "oauth=success&email=" + email + "&name=" + name
                        + "&profileCompleted=true"
                        + profileImageUrlPart;

                log.info("OAuth2 로그인 성공(기존 회원): provider={}, memberId={}", registrationId, member.getId());
                getRedirectStrategy().sendRedirect(request, response, target);
                return;
            }

            socialOAuthService.validateSocialSignUpAllowed(profile, request);
            String pending = jwtTokenProvider.generateSocialSignupToken(
                    profile.provider().name(),
                    profile.providerSubjectId(),
                    profile.email(),
                    profile.displayName());
            response.addHeader(HttpHeaders.SET_COOKIE, buildSocialSignupCookie(pending).toString());

            String target = oauth2FrontendRedirectUrl;
            String sep = target.contains("?") ? "&" : "?";
            String safeName = profile.displayName() != null ? profile.displayName() : "";
            target = target + sep + "oauth=pending"
                    + "&email=" + URLEncoder.encode(profile.email(), StandardCharsets.UTF_8)
                    + "&name=" + URLEncoder.encode(safeName, StandardCharsets.UTF_8);
            log.info("OAuth2 온보딩 대기 토큰 발급: provider={}, email={}", registrationId, profile.email());
            getRedirectStrategy().sendRedirect(request, response, target);
        } catch (ApiException e) {
            log.warn("OAuth2 로그인 실패(비즈니스): {}", e.getMessage());
            String detail = e.getData() != null ? String.valueOf(e.getData()) : e.getErrorCode().getMessage();
            getRedirectStrategy().sendRedirect(request, response, errorRedirect(e.getErrorCode().getCode() + ":" + detail));
        } catch (Exception e) {
            log.error("OAuth2 로그인 처리 오류", e);
            getRedirectStrategy().sendRedirect(request, response, errorRedirect("server_error"));
        }
    }

    private String errorRedirect(String rawMessage) {
        String msg = URLEncoder.encode(rawMessage, StandardCharsets.UTF_8);
        String target = oauth2FrontendRedirectUrl;
        String sep = target.contains("?") ? "&" : "?";
        return target + sep + "oauth=error&message=" + msg;
    }

    private ResponseCookie buildAccessCookie(String token) {
        return ResponseCookie.from("accessToken", token)
                .httpOnly(true)
                .secure(authCookieSecure)
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(authCookieAccessMaxAge)
                .build();
    }

    private ResponseCookie buildRefreshCookie(String token) {
        return ResponseCookie.from("refreshToken", token)
                .httpOnly(true)
                .secure(authCookieSecure)
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(authCookieRefreshMaxAge)
                .build();
    }

    private ResponseCookie buildSocialSignupCookie(String token) {
        return ResponseCookie.from("socialSignupToken", token)
                .httpOnly(true)
                .secure(authCookieSecure)
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(600)
                .build();
    }

    private ResponseCookie clearSocialSignupCookie() {
        return ResponseCookie.from("socialSignupToken", "")
                .httpOnly(true)
                .secure(authCookieSecure)
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(0)
                .build();
    }
}
