package CS.back.domain.member.entity;

import CS.back.domain.event.entity.EventRole;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.util.StringUtils;

@Entity
@Getter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email", nullable = false, unique = true, length = 100)
    private String email;

    /** Gmail 별칭(+태그·점) 등 동일 메일함 중복 가입 방지용 */
    @Column(name = "signup_dedup_key", unique = true, length = 120)
    private String signupDedupKey;

    /** 소셜 전용 가입 시 null (로그인은 소셜만 사용) */
    @Column(name = "password")
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(name = "oauth_provider", length = 20)
    private OAuthProvider oauthProvider;

    /** 제공자 쪽 고유 사용자 식별자 (sub / id 등) */
    @Column(name = "oauth_provider_id", length = 128)
    private String oauthProviderId;

    @Column(name = "name", nullable = false)
    private String name;

    /** 소셜 온보딩 전까지 null 가능 */
    @Column(name = "address")
    private String address;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender")
    private Gender gender;

    /** 소셜 온보딩 전까지 null 가능 */
    @Column(name = "birthday")
    private String birthday;

    /** LOCAL 가입·관리자 생성은 true, 소셜 최초 가입은 false 후 온보딩에서 true */
    @Column(name = "profile_completed", nullable = false)
    @ColumnDefault("true")
    private boolean profileCompleted;

    /** S3 등 프로필 이미지 전체 URL */
    @Column(name = "profile_image_url", length = 2048)
    private String profileImageUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Role role;

    @Column(name = "terms_agreed_at")
    private LocalDateTime termsAgreedAt;

    @Column(name = "privacy_policy_agreed_at")
    private LocalDateTime privacyPolicyAgreedAt;

    // EventRole 연관관계
    @Builder.Default
    @OneToMany(mappedBy = "member", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    private List<EventRole> eventRoles = new ArrayList<>();

    public static Member createMember(
            String email,
            String password,
            String name,
            String address,
            Gender gender,
            String birthday,
            String profileImageUrl
    ) {
        LocalDateTime now = LocalDateTime.now();
        return Member.builder()
                .email(email)
                .password(password)
                .name(name)
                .address(address)
                .gender(gender)
                .birthday(birthday)
                .profileCompleted(true)
                .profileImageUrl(profileImageUrl)
                .role(Role.USER)
                .oauthProvider(OAuthProvider.LOCAL)
                .oauthProviderId(null)
                .termsAgreedAt(now)
                .privacyPolicyAgreedAt(now)
                .build();
    }

    /*
     * 관리자 생성 메서드 (역할: ADMIN)
     */
    public static Member createAdmin(
            String email,
            String password,
            String name,
            String address,
            Gender gender,
            String birthday,
            String profileImageUrl
    ) {
        LocalDateTime now = LocalDateTime.now();
        return Member.builder()
                .email(email)
                .password(password)
                .name(name)
                .address(address)
                .gender(gender)
                .birthday(birthday)
                .profileCompleted(true)
                .profileImageUrl(profileImageUrl)
                .role(Role.ADMIN)
                .oauthProvider(OAuthProvider.LOCAL)
                .oauthProviderId(null)
                .termsAgreedAt(now)
                .privacyPolicyAgreedAt(now)
                .build();
    }

    /**
     * 소셜(OAuth2) 신규 가입용. 비밀번호 미사용. 주소·성별·생일은 온보딩에서 입력.
     */
    public static Member createOAuthMember(String email, String name, OAuthProvider provider, String providerId) {
        return Member.builder()
                .email(email)
                .password(null)
                .name(name)
                .address(null)
                .gender(null)
                .birthday(null)
                .profileCompleted(false)
                .profileImageUrl(null)
                .role(Role.USER)
                .oauthProvider(provider)
                .oauthProviderId(providerId)
                .termsAgreedAt(null)
                .privacyPolicyAgreedAt(null)
                .build();
    }

    /*
     * 사용자 역할 업데이트
     */
    public void updateRole(Role newRole) {
        this.role = newRole;
    }

    /*
     * 사용자 정보 업데이트
     */
    public void updateMemberInfo(String password, String name, String address, Gender gender, String birthday) {
        if (StringUtils.hasText(password)) {
            this.password = password;
        }
        this.name = name;
        this.address = address;
        this.gender = gender;
        this.birthday = birthday;
        this.profileCompleted = true;
    }

    /**
     * 소셜 온보딩 등 비밀번호 없이 프로필 필수 항목만 채울 때.
     */
    public void completeProfileDetails(String name, String address, Gender gender, String birthday) {
        if (StringUtils.hasText(name)) {
            this.name = name;
        }
        this.address = address;
        this.gender = gender;
        this.birthday = birthday;
        this.profileCompleted = true;
    }

    public void acceptRequiredPolicies() {
        LocalDateTime now = LocalDateTime.now();
        if (this.termsAgreedAt == null) {
            this.termsAgreedAt = now;
        }
        if (this.privacyPolicyAgreedAt == null) {
            this.privacyPolicyAgreedAt = now;
        }
    }

    /*
     * 비밀번호 업데이트
     */
    public void updatePassword(String password) {
        this.password = password;
    }

    public void updateProfileImageUrl(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
    }

    /** Gmail 별칭 등 동일 메일함 중복 가입 방지 키 (가입 완료 시 1회 설정) */
    public void assignSignupDedupKey(String signupDedupKey) {
        this.signupDedupKey = signupDedupKey;
    }

    // EventRole 헬퍼
    public void addEventRole(EventRole eventRole) {
        eventRoles.add(eventRole);
        eventRole.setMember(this);
    }

    public void removeEventRole(EventRole eventRole) {
        eventRoles.remove(eventRole);
        eventRole.setMember(null);
    }
}
