package CS.back.global.security.signup;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.registration")
public class SocialSignupProtectionProperties {

    /** false면 신규 소셜 가입(온보딩 대기)만 차단, 기존 소셜 로그인은 허용 */
    private boolean socialSignupEnabled = true;

    /** 동일 IP에서 하루에 허용할 신규 소셜 가입 시도(온보딩 진입) 횟수 */
    private int maxSocialSignupAttemptsPerIpPerDay = 5;

    /** Google email_verified=false 차단 */
    private boolean requireGoogleEmailVerified = true;

    /** @oauth.generated 이메일로 신규 가입 차단 */
    private boolean blockOauthGeneratedEmail = true;

    /** Gmail 점/플러스 별칭 동일 메일함 중복 가입 차단 */
    private boolean gmailDedupEnabled = true;
}
