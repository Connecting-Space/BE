package CS.back.global.oauth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class OAuth2LoginFailureHandler extends SimpleUrlAuthenticationFailureHandler {

    @Value("${app.oauth2.frontend-redirect-url:http://localhost:3000/oauth/callback}")
    private String oauth2FrontendRedirectUrl;

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException {
        log.warn("OAuth2 로그인 실패: {}", exception.getMessage());
        String msg = URLEncoder.encode(exception.getMessage() != null ? exception.getMessage() : "oauth_failed", StandardCharsets.UTF_8);
        String target = oauth2FrontendRedirectUrl;
        String sep = target.contains("?") ? "&" : "?";
        getRedirectStrategy().sendRedirect(request, response, target + sep + "oauth=error&message=" + msg);
    }
}
