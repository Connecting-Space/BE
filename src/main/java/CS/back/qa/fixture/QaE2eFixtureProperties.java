package CS.back.qa.fixture;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "qa-e2e.fixture-seed")
public record QaE2eFixtureProperties(
        boolean enabled,
        String approval,
        String fingerprint,
        String composeProject,
        String emailDomain,
        String variant) {
    public static final String APPROVAL = "approve-qa-e2e-fixture-seed-once";
    public static final String FINGERPRINT = "fbf3e65d76cc24680c478542aeb0f01dc9ad5a7bebd0b187c8ac2e33a867e7f1";
    public static final String BASELINE_VARIANT = "baseline";
    public static final String PUBLIC_DETAIL_VARIANT = "public-detail";
    public static final String PUBLIC_DETAIL_APPROVAL = "approve-qa-e2e-public-detail-fixture-once";
    public static final String PUBLIC_DETAIL_FINGERPRINT = "f6ec3972d6b4c79d2c3611e09343ae51e4d0485cf4d26c749337f43170e18e73";

    /**
     * 보조 생성자가 있어도 Spring Boot가 외부 설정을 canonical record 생성자로 바인딩하도록
     * 명시한다.
     */
    @ConstructorBinding
    public QaE2eFixtureProperties {
    }

    /** 기존 bootstrap 호출부의 다섯 값 계약을 보존한다. */
    public QaE2eFixtureProperties(boolean enabled, String approval, String fingerprint, String composeProject, String emailDomain) {
        this(enabled, approval, fingerprint, composeProject, emailDomain, BASELINE_VARIANT);
    }

    public String normalizedVariant() {
        return variant == null || variant.isBlank() ? BASELINE_VARIANT : variant;
    }
}
