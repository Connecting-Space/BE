package CS.back.domain.auth.service;

import CS.back.domain.auth.dto.LoginRequestDto;
import CS.back.domain.auth.dto.LoginResponseDto;
import CS.back.domain.auth.dto.LoginResult;
import CS.back.domain.auth.mapper.AuthMapper;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import CS.back.global.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final MemberRepository memberRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;
    private final AuthMapper authMapper;

    @Override
    @Transactional
    public LoginResult login(LoginRequestDto request) {
        log.info("사용자 로그인 시도: email={}", request.getEmail());

        // 이메일로 유저 조회
        Member member = memberRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND, "존재하지 않는 이메일입니다."));

        // 소셜 전용 계정
        if (member.getPassword() == null) {
            log.warn("로그인 실패 - 소셜 가입 계정: email={}", request.getEmail());
            throw new ApiException(ErrorCode.INVALID_PASSWORD, "소셜 로그인으로 가입한 계정입니다. 구글·네이버·카카오 로그인을 이용해 주세요.");
        }

        // 비밀번호 일치 확인
        if (!passwordEncoder.matches(request.getPassword(), member.getPassword())) {
            log.warn("로그인 실패 - 비밀번호 불일치: email={}", request.getEmail());
            throw new ApiException(ErrorCode.INVALID_PASSWORD, "비밀번호가 일치하지 않습니다.");
        }

        // Access Token 생성
        String accessToken = jwtTokenProvider.generateAccessToken(member.getId());

        // Refresh Token 생성
        String refreshToken = jwtTokenProvider.generateRefreshToken(member.getId());

        LoginResponseDto userInfo = authMapper.toLoginResponseDto(member);

        log.info("사용자 로그인 성공: memberId={}, role={}", member.getId(), member.getRole());

        // 사용자 정보와 토큰들 함께 응답
        return new LoginResult(member.getId(), accessToken, refreshToken, userInfo);
    }

    @Override
    public String logout() {
        log.info("사용자 로그아웃 요청 처리");

        try {
            log.info("로그아웃 처리 완료");
            return "로그아웃이 완료되었습니다.";

        } catch (Exception e) {
            log.error("로그아웃 처리 중 오류 발생", e);
            throw new ApiException(ErrorCode.INTERNAL_SERVER_ERROR, "로그아웃 처리 중 오류가 발생했습니다.");
        }
    }

    @Override
    public String refreshAccessToken(Long memberId) {
        log.info("Access Token 재발급 요청: memberId={}", memberId);

        try {
            // 사용자 조회 (역할 확인용)
            Member member = memberRepository.findById(memberId)
                    .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND, "사용자를 찾을 수 없습니다."));

            // 새로운 Access Token 생성
            String newAccessToken = jwtTokenProvider.generateAccessToken(memberId);

            log.info("Access Token 재발급 완료: memberId={}, role={}", memberId);
            return newAccessToken;

        } catch (ApiException e) {
            log.error("Access Token 재발급 실패: memberId={}, error={}", memberId, e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("Access Token 재발급 중 예상치 못한 오류: memberId={}", memberId, e);
            throw new ApiException(ErrorCode.INTERNAL_SERVER_ERROR, "Access Token 재발급 중 오류가 발생했습니다.");
        }
    }
}
