package CS.back.domain.auth.service;

import CS.back.domain.auth.dto.LoginRequestDto;
import CS.back.domain.auth.dto.LoginResult;
import org.springframework.stereotype.Service;

@Service
public interface AuthService {
    LoginResult login(LoginRequestDto requestDto);
    String logout();
    String refreshAccessToken(Long memberId);
}
