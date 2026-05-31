package CS.back.global.security.ratelimit;

import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
public class RateLimitGuard {

    private static final Duration MINUTES_15 = Duration.ofMinutes(15);
    private static final Duration MINUTES_10 = Duration.ofMinutes(10);
    private static final Duration MINUTES_1 = Duration.ofMinutes(1);
    private static final Duration HOURS_1 = Duration.ofHours(1);

    private final RateLimitProperties properties;
    private final InMemoryRateLimitService rateLimitService;

    public void assertLoginAllowed(String clientIp, String email) {
        if (!properties.isEnabled()) {
            return;
        }
        String ip = normalize(clientIp);
        if (!rateLimitService.tryAcquire("login:ip", ip, properties.getLogin().getIpMaxPer15Minutes(), MINUTES_15)) {
            throw rateLimited("로그인 시도 횟수가 많습니다. 15분 후 다시 시도해 주세요.");
        }
        if (StringUtils.hasText(email)) {
            String normalizedEmail = email.trim().toLowerCase();
            if (!rateLimitService.tryAcquire(
                    "login:email", normalizedEmail, properties.getLogin().getEmailMaxPer15Minutes(), MINUTES_15)) {
                throw rateLimited("해당 이메일의 로그인 시도 횟수가 많습니다. 15분 후 다시 시도해 주세요.");
            }
        }
    }

    public void assertSignupAllowed(String clientIp) {
        if (!properties.isEnabled()) {
            return;
        }
        int max = properties.getSignup().getIpMaxPerDay();
        if (rateLimitService.isDailyLimitReached("signup:ip", normalize(clientIp), max)) {
            throw new ApiException(
                    ErrorCode.SIGNUP_RATE_LIMITED,
                    "오늘 이 네트워크에서는 더 이상 계정을 만들 수 없습니다. 내일 다시 시도하거나 다른 네트워크를 이용해 주세요.");
        }
    }

    /** 이메일·소셜 가입이 DB에 저장된 뒤에만 호출 */
    public void recordSignupSuccess(String clientIp) {
        if (!properties.isEnabled()) {
            return;
        }
        rateLimitService.recordDailySuccess("signup:ip", normalize(clientIp));
    }

    public void assertRefreshAllowed(String clientIp) {
        if (!properties.isEnabled()) {
            return;
        }
        if (!rateLimitService.tryAcquire(
                "refresh:ip", normalize(clientIp), properties.getRefresh().getIpMaxPerMinute(), MINUTES_1)) {
            throw rateLimited("토큰 재발급 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    public void assertAnalyticsAllowed(String clientIp) {
        if (!properties.isEnabled()) {
            return;
        }
        if (!rateLimitService.tryAcquire(
                "analytics:ip", normalize(clientIp), properties.getAnalytics().getIpMaxPerMinute(), MINUTES_1)) {
            throw rateLimited("분석 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    public void assertInvitePreviewAllowed(String clientIp) {
        if (!properties.isEnabled()) {
            return;
        }
        if (!rateLimitService.tryAcquire(
                "invite:preview:ip",
                normalize(clientIp),
                properties.getInvite().getPreviewIpMaxPer15Minutes(),
                MINUTES_15)) {
            throw rateLimited("초대 미리보기 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    public void assertInviteClaimAllowed(String clientIp) {
        if (!properties.isEnabled()) {
            return;
        }
        if (!rateLimitService.tryAcquire(
                "invite:claim:ip",
                normalize(clientIp),
                properties.getInvite().getClaimIpMaxPer15Minutes(),
                MINUTES_15)) {
            throw rateLimited("초대 수락 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    public void assertCheckEmailAllowed(String clientIp) {
        if (!properties.isEnabled()) {
            return;
        }
        if (!rateLimitService.tryAcquire(
                "check-email:ip",
                normalize(clientIp),
                properties.getCheckEmail().getIpMaxPer15Minutes(),
                MINUTES_15)) {
            throw rateLimited("이메일 확인 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    public void assertEmailVerificationSendAllowed(String clientIp, String email) {
        if (!properties.isEnabled()) {
            return;
        }
        String ip = normalize(clientIp);
        if (!rateLimitService.tryAcquire(
                "email-verify:send:ip",
                ip,
                properties.getEmailVerification().getSendIpMaxPerHour(),
                HOURS_1)) {
            throw rateLimited("인증 메일 발송 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
        if (StringUtils.hasText(email)) {
            String normalizedEmail = email.trim().toLowerCase();
            if (!rateLimitService.tryAcquire(
                    "email-verify:send:email",
                    normalizedEmail,
                    properties.getEmailVerification().getSendEmailMaxPerHour(),
                    HOURS_1)) {
                throw rateLimited("해당 이메일로 인증 메일을 너무 많이 요청했습니다. 잠시 후 다시 시도해 주세요.");
            }
        }
    }

    public void assertEmailVerificationVerifyAllowed(String clientIp, String email) {
        if (!properties.isEnabled()) {
            return;
        }
        String ip = normalize(clientIp);
        if (!rateLimitService.tryAcquire(
                "email-verify:verify:ip",
                ip,
                properties.getEmailVerification().getVerifyIpMaxPerHour(),
                HOURS_1)) {
            throw rateLimited("인증번호 확인 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
        if (StringUtils.hasText(email)) {
            String normalizedEmail = email.trim().toLowerCase();
            if (!rateLimitService.tryAcquire(
                    "email-verify:verify:email",
                    normalizedEmail,
                    properties.getEmailVerification().getVerifyEmailMaxPerHour(),
                    HOURS_1)) {
                throw rateLimited("해당 이메일의 인증번호 확인 시도가 너무 많습니다. 잠시 후 다시 시도해 주세요.");
            }
        }
    }

    public void assertTempPasswordAllowed(String clientIp, String email) {
        if (!properties.isEnabled()) {
            return;
        }
        String ip = normalize(clientIp);
        if (!rateLimitService.tryAcquire(
                "temp-password:ip", ip, properties.getTempPassword().getIpMaxPerHour(), HOURS_1)) {
            throw rateLimited("임시 비밀번호 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
        if (StringUtils.hasText(email)) {
            String normalizedEmail = email.trim().toLowerCase();
            if (!rateLimitService.tryAcquire(
                    "temp-password:email",
                    normalizedEmail,
                    properties.getTempPassword().getEmailMaxPerHour(),
                    HOURS_1)) {
                throw rateLimited("해당 이메일의 임시 비밀번호 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
            }
        }
    }

    public void assertCommentCreateAllowed(Long memberId) {
        if (!properties.isEnabled() || memberId == null) {
            return;
        }
        if (!rateLimitService.tryAcquire(
                "comment:create:member",
                String.valueOf(memberId),
                properties.getComment().getMemberMaxPerMinute(),
                MINUTES_1)) {
            throw rateLimited("댓글 작성 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    public void assertLikeToggleAllowed(Long memberId) {
        if (!properties.isEnabled() || memberId == null) {
            return;
        }
        if (!rateLimitService.tryAcquire(
                "like:toggle:member",
                String.valueOf(memberId),
                properties.getLike().getMemberMaxPerMinute(),
                MINUTES_1)) {
            throw rateLimited("좋아요 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    public void assertParticipationRequestAllowed(Long memberId, Long eventId) {
        if (!properties.isEnabled() || memberId == null || eventId == null) {
            return;
        }
        String subject = memberId + ":event:" + eventId;
        if (!rateLimitService.tryAcquireDaily(
                "participation:member",
                subject,
                properties.getParticipation().getMemberMaxPerDayPerEvent())) {
            throw rateLimited("오늘 이 이벤트에 대한 참가 신청 시도 횟수를 초과했습니다.");
        }
    }

    public void assertInviteMintAllowed(Long memberId) {
        if (!properties.isEnabled() || memberId == null) {
            return;
        }
        if (!rateLimitService.tryAcquireDaily(
                "invite:mint:member",
                String.valueOf(memberId),
                properties.getInviteMint().getMemberMaxPerDay())) {
            throw rateLimited("오늘 생성 가능한 초대 링크 수를 초과했습니다.");
        }
    }

    public void assertUploadAllowed(Long memberId) {
        if (!properties.isEnabled() || memberId == null) {
            return;
        }
        if (!rateLimitService.tryAcquire(
                "upload:member",
                String.valueOf(memberId),
                properties.getUpload().getMemberMaxPerHour(),
                HOURS_1)) {
            throw rateLimited("파일 업로드 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    public void assertWriteAllowed(Long memberId, String action) {
        if (!properties.isEnabled() || memberId == null) {
            return;
        }
        String subject = memberId + ":" + action;
        if (!rateLimitService.tryAcquire(
                "write:member",
                subject,
                properties.getWrite().getMemberMaxPer10Minutes(),
                MINUTES_10)) {
            throw rateLimited("요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    private static String normalize(String clientIp) {
        return StringUtils.hasText(clientIp) ? clientIp.trim() : "unknown";
    }

    private static ApiException rateLimited(String message) {
        return new ApiException(ErrorCode.RATE_LIMIT_EXCEEDED, message);
    }
}
