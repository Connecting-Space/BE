
package CS.back.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String requestURI = request.getRequestURI();
        String method = request.getMethod();

        log.debug("=== JWT Filter 실행 ===");
        log.debug("URI: {}", requestURI);
        log.debug("Method: {}", method);

        try {
            // 1. Authorization 헤더 또는 쿠키에서 토큰 추출
            String token = resolveToken(request);

            log.debug("추출된 토큰: {}", token != null ? "EXISTS" : "NULL");

            // 2. 토큰이 존재하고 유효하면
            if (StringUtils.hasText(token)) {
                boolean isValid = jwtTokenProvider.validateToken(token);

                log.debug("토큰 유효성: {}", isValid);

                if (isValid) {
                    // 사용자 ID와 Role 추출
                    Long memberId = jwtTokenProvider.getMemberIdFromToken(token);
                    String role = jwtTokenProvider.getRoleFromToken(token);

                    log.debug("사용자 ID: {}, Role: {}", memberId, role);

                    // 3. 인증 객체 생성
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    memberId,
                                    null,
                                    jwtTokenProvider.getAuthorities(role)
                            );

                    authentication.setDetails(
                            new WebAuthenticationDetailsSource()
                                    .buildDetails(request)
                    );

                    // 4. SecurityContext에 인증 객체 저장
                    SecurityContextHolder.getContext()
                            .setAuthentication(authentication);

                    log.debug("인증 성공!");
                } else {
                    log.debug("토큰이 유효하지 않음");
                }
            } else {
                log.debug("토큰이 없음");
            }
        } catch (Exception e) {
            log.warn("JWT 필터 예외 발생", e);
            SecurityContextHolder.clearContext();
        }

        log.debug("다음 필터로 진행");

        // 5. 다음 필터로 요청 전달
        filterChain.doFilter(request, response);
    }

    /**
     * 요청 헤더 및 쿠키에서 JWT 토큰을 추출한다.
     */
    private String resolveToken(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");

        if (StringUtils.hasText(bearerToken)
                && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }

        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("accessToken".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }

        return null;
    }
}
