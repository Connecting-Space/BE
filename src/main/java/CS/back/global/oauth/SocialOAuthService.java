package CS.back.global.oauth;

import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.OAuthProvider;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class SocialOAuthService {

    private final MemberRepository memberRepository;

    @Transactional
    public Member findOrCreateMember(OAuth2UserProfile profile) {
        return memberRepository
                .findByOauthProviderAndOauthProviderId(profile.provider(), profile.providerSubjectId())
                .orElseGet(() -> registerNewOrLink(profile));
    }

    private Member registerNewOrLink(OAuth2UserProfile profile) {
        Optional<Member> byEmail = memberRepository.findByEmail(profile.email());
        if (byEmail.isPresent()) {
            Member existing = byEmail.get();
            if (existing.getOauthProvider() == null || existing.getOauthProvider() == OAuthProvider.LOCAL) {
                log.warn("이메일 충돌: 이미 일반 가입. email={}", profile.email());
                throw new ApiException(
                        ErrorCode.EMAIL_ALREADY_EXISTS,
                        "이미 동일 이메일로 일반 회원가입된 계정입니다. 이메일·비밀번호 로그인을 이용해 주세요."
                );
            }
            log.warn("이메일 충돌: 다른 소셜 가입. email={}", profile.email());
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS, "이미 다른 소셜 계정으로 가입된 이메일입니다.");
        }
        return memberRepository.save(
                Member.createOAuthMember(
                        profile.email(),
                        profile.displayName(),
                        profile.provider(),
                        profile.providerSubjectId()
                )
        );
    }
}
