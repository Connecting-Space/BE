package CS.back.global.security.signup;

import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.oauth.OAuth2UserProfile;
import CS.back.global.response.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class SocialSignupProtectionService {

    private final SocialSignupProtectionProperties properties;
    private final MemberRepository memberRepository;

    private final ConcurrentHashMap<String, AtomicInteger> socialSignupAttemptsByIpDay = new ConcurrentHashMap<>();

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
        assertIpRateLimit(resolveClientIp(request));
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

    private void assertIpRateLimit(String clientIp) {
        int max = properties.getMaxSocialSignupAttemptsPerIpPerDay();
        if (max <= 0) {
            return;
        }
        String key = clientIp + ":" + LocalDate.now();
        AtomicInteger counter =
                socialSignupAttemptsByIpDay.computeIfAbsent(key, ignored -> new AtomicInteger(0));
        int next = counter.incrementAndGet();
        if (next > max) {
            throw new ApiException(
                    ErrorCode.SIGNUP_RATE_LIMITED,
                    "오늘 이 네트워크에서 허용된 소셜 가입 시도 횟수를 초과했습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    static String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            String first = forwarded.split(",")[0].trim();
            if (StringUtils.hasText(first)) {
                return first;
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(realIp)) {
            return realIp.trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
