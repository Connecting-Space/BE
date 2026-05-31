package CS.back.global.security.signup;

import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.oauth.OAuth2UserProfile;
import CS.back.global.response.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class SocialSignupProtectionService {

    private final SocialSignupProtectionProperties properties;
    private final MemberRepository memberRepository;

    /**
     * OAuth 신규 가입(온보딩 pending) 직전 검사. 기존 회원 로그인 경로에서는 호출하지 않습니다.
     */
    public void assertNewSocialSignupAllowed(OAuth2UserProfile profile, HttpServletRequest request) {
        if (!properties.isSocialSignupEnabled()) {
            throw new ApiException(
                    ErrorCode.SIGNUP_DISABLED,
                    "현재 소셜 회원가입이 제한되어 있습니다. 문의해 주세요.");
        }

        assertProfileEmailPolicy(profile);
        assertNotDuplicateMailbox(profile);
    }

    /** 가입 완료 시 dedup 키 저장 전 마지막 검사 */
    public void assertSignupDedupKeyAvailable(String email) {
        assertProfileEmailPolicyForEmail(email);
        if (!properties.isGmailDedupEnabled()) {
            return;
        }
        String dedupKey = SignupDedupKeyUtil.fromEmail(email);
        if (!StringUtils.hasText(dedupKey)) {
            return;
        }
        if (memberRepository.existsBySignupDedupKey(dedupKey)) {
            throw new ApiException(
                    ErrorCode.EMAIL_ALREADY_EXISTS,
                    "이미 가입된 Google 메일함입니다. 기존 계정으로 로그인해 주세요.");
        }
    }

    public String resolveSignupDedupKey(String email) {
        if (!properties.isGmailDedupEnabled() || !StringUtils.hasText(email)) {
            return null;
        }
        String key = SignupDedupKeyUtil.fromEmail(email);
        return StringUtils.hasText(key) ? key : null;
    }

    private void assertProfileEmailPolicy(OAuth2UserProfile profile) {
        assertProfileEmailPolicyForEmail(profile.email());
        if (properties.isRequireGoogleEmailVerified()
                && profile.provider() == CS.back.domain.member.entity.OAuthProvider.GOOGLE
                && !profile.emailVerified()) {
            throw new ApiException(
                    ErrorCode.SIGNUP_NOT_ALLOWED,
                    "Google 이메일 인증이 완료되지 않은 계정은 가입할 수 없습니다.");
        }
    }

    private void assertProfileEmailPolicyForEmail(String email) {
        if (properties.isBlockOauthGeneratedEmail() && SignupDedupKeyUtil.isOAuthGeneratedEmail(email)) {
            throw new ApiException(
                    ErrorCode.SIGNUP_NOT_ALLOWED,
                    "이메일 정보가 없는 Google 계정은 가입할 수 없습니다. Google 로그인 시 이메일 제공에 동의해 주세요.");
        }
    }

    private void assertNotDuplicateMailbox(OAuth2UserProfile profile) {
        if (!properties.isGmailDedupEnabled()) {
            return;
        }
        String dedupKey = SignupDedupKeyUtil.fromEmail(profile.email());
        if (!StringUtils.hasText(dedupKey)) {
            return;
        }
        if (memberRepository.existsBySignupDedupKey(dedupKey)) {
            throw new ApiException(
                    ErrorCode.EMAIL_ALREADY_EXISTS,
                    "이미 가입된 Google 메일함입니다. 기존 계정으로 로그인해 주세요.");
        }
    }

}
