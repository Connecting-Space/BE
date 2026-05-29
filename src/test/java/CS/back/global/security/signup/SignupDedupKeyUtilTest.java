package CS.back.global.security.signup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SignupDedupKeyUtilTest {

    @Test
    void gmailAliasesShareDedupKey() {
        String a = SignupDedupKeyUtil.fromEmail("user.name@gmail.com");
        String b = SignupDedupKeyUtil.fromEmail("user+spam@gmail.com");
        String c = SignupDedupKeyUtil.fromEmail("USERNAME@googlemail.com");
        assertEquals(a, b);
        assertEquals(a, c);
    }

    @Test
    void detectsOAuthGeneratedEmail() {
        assertTrue(SignupDedupKeyUtil.isOAuthGeneratedEmail("google_abc@oauth.generated"));
    }
}
