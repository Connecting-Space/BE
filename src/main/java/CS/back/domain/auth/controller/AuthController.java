package CS.back.domain.auth.controller;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.auth.dto.CsrfTokenResponse;
import CS.back.domain.auth.dto.LoginRequestDto;
import CS.back.domain.auth.dto.LoginResponseDto;
import CS.back.domain.auth.dto.LoginResult;
import CS.back.domain.auth.service.AuthService;
import CS.back.domain.member.dto.MemberInfoResponseDto;
import CS.back.domain.member.dto.MemberOnboardingRequestDto;
import CS.back.domain.member.service.MemberService;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.ErrorCode;
import CS.back.global.response.SuccessCode;
import CS.back.global.security.JwtTokenProvider;
import CS.back.global.security.ratelimit.ClientIpResolver;
import CS.back.global.security.ratelimit.RateLimitGuard;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthService authService;
    private final AnalyticsLogService analyticsLogService;
    private final JwtTokenProvider jwtTokenProvider;
    private final MemberService memberService;
    private final RateLimitGuard rateLimitGuard;
    private final CsrfTokenRepository csrfTokenRepository;
    // 쿠키 설정을 프로퍼티로 주입
    @Value("${auth.cookie.secure:true}")
    private boolean authCookieSecure;

    @Value("${auth.cookie.sameSite:None}")
    private String authCookieSameSite;

    @Value("${auth.cookie.path:/}")
    private String authCookiePath;

    @Value("${auth.cookie.access-max-age:3600}")
    private long authCookieAccessMaxAge;

    @Value("${auth.cookie.refresh-max-age:604800}")
    private long authCookieRefreshMaxAge;

    @GetMapping("/csrf")
    public ResponseEntity<ApiResponse<CsrfTokenResponse>> csrf(HttpServletRequest request) {
        Object attribute = request.getAttribute(CsrfToken.class.getName());
        if (!(attribute instanceof CsrfToken csrfToken)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        String token = csrfToken.getToken();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.onSuccess(new CsrfTokenResponse(csrfToken.getHeaderName(), token)));
    }

    // 사용자 로그인
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponseDto>> login(
            @Valid @RequestBody LoginRequestDto request,
            HttpServletRequest httpRequest,
            HttpServletResponse response
    ) {
        log.info("사용자 로그인 요청: email={}", request.getEmail());

        rateLimitGuard.assertLoginAllowed(ClientIpResolver.resolve(httpRequest), request.getEmail());

        LoginResult result = authService.login(request);
        String accessToken = result.getAccessToken();
        String refreshToken = result.getRefreshToken();

        // 비로그인 활동 로그(visitor) -> 로그인 회원 로그(member) 병합
        String visitorUuid = analyticsLogService.resolveVisitorUuid(request.getVisitorUuid(), httpRequest);
        analyticsLogService.mergeAnonymousVisitorToMember(result.getMemberId(), visitorUuid);
        analyticsLogService.trackMemberAction(
                result.getMemberId(), AnalyticsActionType.MEMBER_LOGIN, null, null, null, httpRequest);

        // Access Token 쿠키 생성
        ResponseCookie accessCookie = ResponseCookie.from("accessToken", accessToken)
                .httpOnly(true)
                .secure(authCookieSecure) // 프로퍼티 기반
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(authCookieAccessMaxAge) // seconds
                .build();

        // Refresh Token 쿠키 생성
        ResponseCookie refreshCookie = ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true)
                .secure(authCookieSecure) // 프로퍼티 기반
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(authCookieRefreshMaxAge) // seconds
                .build();

        // 쿠키 헤더에 추가
        response.addHeader(HttpHeaders.SET_COOKIE, accessCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());

        // 응답에는 사용자 정보만 포함
        return ApiResponse.toResponseEntity(SuccessCode.OK, result.getUserInfo());
    }

    // 사용자 로그아웃
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<String>> logout(
            @AuthenticationPrincipal Long memberId,
            HttpServletRequest request,
            HttpServletResponse response) {
        log.info("사용자 로그아웃 요청");

        if (memberId != null) {
            analyticsLogService.trackMemberAction(
                    memberId, AnalyticsActionType.MEMBER_LOGOUT, null, null, null, request);
        }

        // 서비스에서 로그아웃 처리
        String logoutMessage = authService.logout();

        // Access Token 쿠키 삭제
        ResponseCookie accessCookie = ResponseCookie.from("accessToken", "")
                .httpOnly(true)
                .secure(authCookieSecure)
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(0)
                .build();

        // Refresh Token 쿠키 삭제
        ResponseCookie refreshCookie = ResponseCookie.from("refreshToken", "")
                .httpOnly(true)
                .secure(authCookieSecure)
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(0)
                .build();

        // 쿠키 헤더에 추가
        response.addHeader(HttpHeaders.SET_COOKIE, accessCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());
        csrfTokenRepository.saveToken(null, request, response);

        return ApiResponse.toResponseEntity(SuccessCode.OK, logoutMessage);
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<String>> refreshToken(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        log.info("Access Token 재발급 요청");

        // Refresh Token 추출
        String refreshToken = jwtTokenProvider.resolveRefreshTokenFromCookie(request);

        // Refresh Token 존재 여부 검증
        if (refreshToken == null) {
            throw new ApiException(ErrorCode.MISSING_JWT_TOKEN, "Refresh Token이 없습니다.");
        }

        // Refresh Token 유효성 검증
        if (!jwtTokenProvider.validateToken(refreshToken)) {
            throw new ApiException(ErrorCode.INVALID_JWT_TOKEN, "유효하지 않은 Refresh Token입니다.");
        }

        // Refresh Token인지 확인
        if (!jwtTokenProvider.isRefreshToken(refreshToken)) {
            throw new ApiException(ErrorCode.INVALID_JWT_TOKEN, "Refresh Token이 아닙니다.");
        }

        // Refresh Token에서 사용자 ID 추출
        Long userId = jwtTokenProvider.getMemberIdFromToken(refreshToken);

        // 새로운 Access Token 생성 (사용자 정보 조회)
        String newAccessToken = authService.refreshAccessToken(userId);

        // 새로운 Access Token 쿠키 생성
        ResponseCookie accessCookie = ResponseCookie.from("accessToken", newAccessToken)
                .httpOnly(true)
                .secure(authCookieSecure)
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(authCookieAccessMaxAge) // seconds
                .build();

        // 쿠키 헤더에 추가
        response.addHeader(HttpHeaders.SET_COOKIE, accessCookie.toString());

        return ApiResponse.toResponseEntity(SuccessCode.OK, "Access Token이 재발급되었습니다.");
    }

    @PostMapping("/social/complete-signup")
    public ResponseEntity<ApiResponse<MemberInfoResponseDto>> completeSocialSignup(
            @Valid @RequestBody MemberOnboardingRequestDto requestDto,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        String pendingToken = jwtTokenProvider.resolveSocialSignupTokenFromCookie(request);
        MemberInfoResponseDto userInfo = memberService.completeSocialSignup(pendingToken, requestDto, request);
        analyticsLogService.trackMemberAction(
                userInfo.getId(), AnalyticsActionType.MEMBER_SIGNUP, null, null, "SOCIAL", request);

        String accessToken = jwtTokenProvider.generateAccessToken(userInfo.getId());
        String refreshToken = jwtTokenProvider.generateRefreshToken(userInfo.getId());

        ResponseCookie accessCookie = ResponseCookie.from("accessToken", accessToken)
                .httpOnly(true)
                .secure(authCookieSecure)
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(authCookieAccessMaxAge)
                .build();
        ResponseCookie refreshCookie = ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true)
                .secure(authCookieSecure)
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(authCookieRefreshMaxAge)
                .build();
        ResponseCookie clearPendingCookie = ResponseCookie.from("socialSignupToken", "")
                .httpOnly(true)
                .secure(authCookieSecure)
                .sameSite(authCookieSameSite)
                .path(authCookiePath)
                .maxAge(0)
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, accessCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, clearPendingCookie.toString());

        return ApiResponse.toResponseEntity(SuccessCode.OK, userInfo);
    }

}
