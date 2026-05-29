package CS.back.global.security.signup;

import org.springframework.util.StringUtils;

/**
 * Gmail/Googlemail 은 로컬 파트의 점·+태그를 무시하고 동일 메일함으로 취급합니다.
 * 다른 도메인은 소문자 이메일 전체를 키로 사용합니다.
 */
public final class SignupDedupKeyUtil {

    private static final String OAUTH_GENERATED_SUFFIX = "@oauth.generated";

    private SignupDedupKeyUtil() {}

    public static boolean isOAuthGeneratedEmail(String email) {
        if (!StringUtils.hasText(email)) {
            return true;
        }
        return email.trim().toLowerCase().endsWith(OAUTH_GENERATED_SUFFIX);
    }

    public static String fromEmail(String email) {
        if (!StringUtils.hasText(email)) {
            return "";
        }
        String normalized = email.trim().toLowerCase();
        int at = normalized.indexOf('@');
        if (at <= 0 || at == normalized.length() - 1) {
            return normalized;
        }
        String local = normalized.substring(0, at);
        String domain = normalized.substring(at + 1);
        if ("gmail.com".equals(domain) || "googlemail.com".equals(domain)) {
            String localKey = normalizeGmailLocalPart(local);
            return "gmail:" + localKey + "@gmail.com";
        }
        return domain + ":" + local;
    }

    private static String normalizeGmailLocalPart(String local) {
        int plus = local.indexOf('+');
        if (plus >= 0) {
            local = local.substring(0, plus);
        }
        return local.replace(".", "");
    }
}
