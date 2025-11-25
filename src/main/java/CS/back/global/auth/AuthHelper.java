package CS.back.global.auth;

import CS.back.domain.member.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("auth")
@RequiredArgsConstructor
public class AuthHelper {

    private final MemberService memberService;

    public boolean isAdmin(Long memberId) {
        return memberService.isAdmin(memberId);
    }
}
