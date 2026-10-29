package CS.back.global.auth;

import CS.back.domain.member.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component("auth")
@RequiredArgsConstructor
public class AuthHelper {

    private final MemberService memberService;

    public boolean isAdmin(Long memberId) {
        return memberService.isAdmin(memberId);
    }

    /**
     * 서버가 검증한 JWT principal과 요청 memberId가 같은 로그인 회원인지 확인한다.
     * principal은 {@code JwtAuthenticationFilter}가 저장하는 회원 번호(Long)만 신뢰한다.
     */
    public boolean isAuthenticatedSelf(Long memberId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || memberId == null) {
            return false;
        }
        Object principal = authentication.getPrincipal();
        if (!(principal instanceof Long authenticatedMemberId)) {
            return false;
        }
        return authenticatedMemberId.equals(memberId);
    }
}
