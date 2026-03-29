package CS.back.global.oauth;

import CS.back.domain.member.entity.OAuthProvider;

/**
 * OAuth 제공자에서 정규화한 프로필.
 */
public record OAuth2UserProfile(
        OAuthProvider provider,
        String providerSubjectId,
        String email,
        String displayName
) {
}
