package CS.back.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;

//    private static final List<String> EXCLUDE_URLS = List.of(
//            "/api/anon-likes",
//            "/api/anon-comments",
//            "/api/anon-ratings"
//    );

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String requestURI = request.getRequestURI();
//
//        // permitAll 경로는 JWT 검사 스킵
//        if (EXCLUDE_URLS.stream().anyMatch(requestURI::startsWith)) {
//            filterChain.doFilter(request, response);
//            return;
//        }

        String method = request.getMethod();

        System.out.println("=== JWT Filter 실행 ===");
        System.out.println("URI: " + requestURI);
        System.out.println("Method: " + method);

        try {
            // 1. Authorization 헤더에서 토큰 추출
            String token = resolveToken(request);
            System.out.println("추출된 토큰: " + (token != null ? "EXISTS" : "NULL"));

            // 2. 토큰이 존재하고 유효하면
            if (StringUtils.hasText(token)) {
                boolean isValid = jwtTokenProvider.validateToken(token);
                System.out.println("토큰 유효성: " + isValid);

                if (isValid) {
                    // 사용자 ID와 Role 추출
                    Long memberId = jwtTokenProvider.getMemberIdFromToken(token);
                    String role = jwtTokenProvider.getRoleFromToken(token);

                    System.out.println("사용자 ID: " + memberId + ", Role: " + role);

                    // 3. 인증 객체 생성
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    memberId,
                                    null,
                                    jwtTokenProvider.getAuthorities(role)
                            );

                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    // 4. SecurityContext에 인증 객체 저장
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    System.out.println("인증 성공!");
                } else {
                    System.out.println("토큰이 유효하지 않음");
                }
            } else {
                System.out.println("토큰이 없음");
            }
        } catch (Exception e) {
            System.out.println("JWT 필터 예외 발생: " + e.getMessage());
            e.printStackTrace();
            SecurityContextHolder.clearContext();
        }

        System.out.println("다음 필터로 진행");
        // 5. 다음 필터로 요청 전달
        filterChain.doFilter(request, response);
    }

    /**
     * 요청 헤더에서 및 쿠키에서 JWT 토큰을 추출
     */
    private String resolveToken(HttpServletRequest request){
        String bearerToken = request.getHeader("Authorization");
        if(StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }

        if(request.getCookies()!=null) {
            for(jakarta.servlet.http.Cookie cookie : request.getCookies()) {
                if("accessToken".equals(cookie.getName())){
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

}
