package CS.back.global.oauth;

import CS.back.domain.member.entity.OAuthProvider;
import java.util.Map;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.util.StringUtils;

public final class OAuth2AttributeMapper {

    private OAuth2AttributeMapper() {
    }

    public static OAuth2UserProfile map(String registrationId, OAuth2User oauth2User) {
        return switch (registrationId) {
            case "google" -> mapGoogle(oauth2User);
            case "naver" -> mapNaver(oauth2User);
            case "kakao" -> mapKakao(oauth2User);
            default -> throw new IllegalArgumentException("지원하지 않는 OAuth 제공자: " + registrationId);
        };
    }

    private static OAuth2UserProfile mapGoogle(OAuth2User user) {
        String sub = user.getAttribute("sub");
        if (!StringUtils.hasText(sub)) {
            throw new IllegalStateException("구글 로그인: sub 가 없습니다.");
        }
        String email = user.getAttribute("email");
        String name = user.getAttribute("name");
        boolean emailVerified = Boolean.TRUE.equals(user.getAttribute("email_verified"));
        if (!StringUtils.hasText(email)) {
            throw new IllegalStateException("구글 로그인: 이메일 동의가 필요합니다.");
        }
        if (!StringUtils.hasText(name)) {
            name = "Google 사용자";
        }
        return new OAuth2UserProfile(OAuthProvider.GOOGLE, sub, email.trim().toLowerCase(), name, emailVerified);
    }

    @SuppressWarnings("unchecked")
    private static OAuth2UserProfile mapNaver(OAuth2User user) {
        Map<String, Object> response = user.getAttribute("response");
        if (response == null) {
            throw new IllegalStateException("네이버 로그인: response 객체가 없습니다.");
        }
        String id = String.valueOf(response.get("id"));
        if (!StringUtils.hasText(id) || "null".equals(id)) {
            throw new IllegalStateException("네이버 로그인: id 가 없습니다.");
        }
        /*
         * 네이버가 넘겨주는 email은 '연락처 이메일'이라 {id}@naver.com 이 아니며 계정당 고유도 아님.
         * Member.email(UNIQUE)·매칭용으로는 response.id 기반 가상 주소만 사용한다.
         * (연락처 이메일을 쓰려면 별도 컬럼/API가 필요함)
         */
        String email = "naver_" + id + "@oauth.generated";
        String name = (String) response.get("name");
        if (!StringUtils.hasText(name)) {
            name = "네이버 사용자";
        }
        return new OAuth2UserProfile(OAuthProvider.NAVER, id, email, name);
    }

    @SuppressWarnings("unchecked")
    private static OAuth2UserProfile mapKakao(OAuth2User user) {
        Object idObj = user.getAttribute("id");
        if (idObj == null) {
            throw new IllegalStateException("카카오 로그인: id 가 없습니다.");
        }
        String id = String.valueOf(idObj);

        String email = null;
        String nickname = "카카오 사용자";

        Map<String, Object> kakaoAccount = user.getAttribute("kakao_account");
        if (kakaoAccount != null) {
            email = (String) kakaoAccount.get("email");
            Map<String, Object> profile = (Map<String, Object>) kakaoAccount.get("profile");
            if (profile != null && profile.get("nickname") != null) {
                nickname = String.valueOf(profile.get("nickname"));
            }
        }
        if (!StringUtils.hasText(email)) {
            email = "kakao_" + id + "@oauth.generated";
        }
        return new OAuth2UserProfile(OAuthProvider.KAKAO, id, email.toLowerCase(), nickname);
    }
}
