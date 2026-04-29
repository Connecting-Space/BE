package CS.back.domain.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class LoginResult {
    private Long memberId;
    private String accessToken;
    private String refreshToken;
    private LoginResponseDto userInfo;
}
