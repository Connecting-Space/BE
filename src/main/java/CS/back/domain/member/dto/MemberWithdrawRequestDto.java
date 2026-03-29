package CS.back.domain.member.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class MemberWithdrawRequestDto {
    /** 일반(LOCAL) 가입자만 검증에 사용. 소셜은 비워도 됨. */
    private String password;
}
