package CS.back.global.security.ratelimit;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;

    private Login login = new Login();
    private Signup signup = new Signup();
    private Refresh refresh = new Refresh();
    private Analytics analytics = new Analytics();
    private Invite invite = new Invite();
    private EmailVerification emailVerification = new EmailVerification();
    private CheckEmail checkEmail = new CheckEmail();
    private TempPassword tempPassword = new TempPassword();
    private Comment comment = new Comment();
    private Like like = new Like();
    private Participation participation = new Participation();
    private InviteMint inviteMint = new InviteMint();
    private Upload upload = new Upload();
    private Write write = new Write();

    @Getter
    @Setter
    public static class Login {
        private int ipMaxPer15Minutes = 20;
        private int emailMaxPer15Minutes = 10;
    }

    @Getter
    @Setter
    public static class Signup {
        /** IP당 하루 허용 **성공** 가입 수 (실패 시도는 미집계) */
        private int ipMaxPerDay = 1;
    }

    @Getter
    @Setter
    public static class Refresh {
        private int ipMaxPerMinute = 30;
    }

    @Getter
    @Setter
    public static class Analytics {
        private int ipMaxPerMinute = 120;
    }

    @Getter
    @Setter
    public static class Invite {
        private int previewIpMaxPer15Minutes = 30;
        private int claimIpMaxPer15Minutes = 20;
    }

    @Getter
    @Setter
    public static class EmailVerification {
        private int sendIpMaxPerHour = 10;
        private int sendEmailMaxPerHour = 3;
        private int verifyIpMaxPerHour = 20;
        private int verifyEmailMaxPerHour = 10;
    }

    @Getter
    @Setter
    public static class CheckEmail {
        private int ipMaxPer15Minutes = 30;
    }

    @Getter
    @Setter
    public static class TempPassword {
        private int ipMaxPerHour = 5;
        private int emailMaxPerHour = 2;
    }

    @Getter
    @Setter
    public static class Comment {
        private int memberMaxPerMinute = 10;
    }

    @Getter
    @Setter
    public static class Like {
        private int memberMaxPerMinute = 60;
    }

    @Getter
    @Setter
    public static class Participation {
        private int memberMaxPerDayPerEvent = 3;
    }

    @Getter
    @Setter
    public static class InviteMint {
        private int memberMaxPerDay = 20;
    }

    @Getter
    @Setter
    public static class Upload {
        private int memberMaxPerHour = 30;
    }

    @Getter
    @Setter
    public static class Write {
        private int memberMaxPer10Minutes = 15;
    }
}
