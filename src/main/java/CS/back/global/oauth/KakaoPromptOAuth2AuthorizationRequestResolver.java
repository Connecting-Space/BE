package CS.back.global.oauth;

import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/**
 * 카카오 로그인 시 매번 인증 UI를 띄워 다른 계정 선택·재로그인이 가능하도록
 * {@code prompt=login} 을 인가 요청에 추가한다.
 */
public final class KakaoPromptOAuth2AuthorizationRequestResolver implements OAuth2AuthorizationRequestResolver {

    private static final String KAKAO_REGISTRATION_ID = "kakao";
    /** 카카오: 재인증(로그인 화면). 다른 계정으로 넘어가기 쉬움 */
    private static final String KAKAO_PROMPT_LOGIN = "login";

    private final OAuth2AuthorizationRequestResolver delegate;

    public KakaoPromptOAuth2AuthorizationRequestResolver(ClientRegistrationRepository clientRegistrationRepository) {
        this.delegate = new DefaultOAuth2AuthorizationRequestResolver(
                clientRegistrationRepository,
                OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI);
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
        return customize(request, delegate.resolve(request), null);
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String clientRegistrationId) {
        return customize(request, delegate.resolve(request, clientRegistrationId), clientRegistrationId);
    }

    private OAuth2AuthorizationRequest customize(
            HttpServletRequest request,
            OAuth2AuthorizationRequest authorizationRequest,
            String clientRegistrationId) {

        if (authorizationRequest == null) {
            return null;
        }

        String registrationId = clientRegistrationId != null ? clientRegistrationId : registrationIdFromRequest(request);
        if (registrationId == null || !KAKAO_REGISTRATION_ID.equalsIgnoreCase(registrationId)) {
            return authorizationRequest;
        }

        Map<String, Object> parameters = new LinkedHashMap<>(authorizationRequest.getAdditionalParameters());
        parameters.put("prompt", KAKAO_PROMPT_LOGIN);

        return OAuth2AuthorizationRequest.from(authorizationRequest)
                .additionalParameters(parameters)
                .build();
    }

    private String registrationIdFromRequest(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath == null) {
            contextPath = "";
        }
        String prefix = contextPath + OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI + "/";
        if (path == null || !path.startsWith(prefix)) {
            return null;
        }
        String rest = path.substring(prefix.length());
        int slash = rest.indexOf('/');
        return slash < 0 ? rest : rest.substring(0, slash);
    }
}
