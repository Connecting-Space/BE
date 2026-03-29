package CS.back.domain.member.entity;

/**
 * 소셜 로그인 제공자. 일반 이메일 가입은 {@link #LOCAL}.
 */
public enum OAuthProvider {
    LOCAL,
    GOOGLE,
    NAVER,
    KAKAO
}
