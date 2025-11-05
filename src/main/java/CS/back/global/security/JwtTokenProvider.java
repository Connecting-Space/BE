package CS.back.global.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Key;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenProvider {

    // application.yml에서 주입될 시크릿 키
    @Value("${jwt.secret}")
    private String secretKey;

    // 토큰 만료 시간 (ms 단위)
    @Value("${jwt.expiration}")
    private long expirationTime;

    private Key key;

    // Base64 인코딩된 키로 변환 (객체 초기화 시)
    @PostConstruct
    protected void init() {
        byte[] decodedKey = Base64.getEncoder().encode(secretKey.getBytes());
        this.key = Keys.hmacShaKeyFor(decodedKey);
    }

    /**
     * 토큰 생성
     * @param memberId 사용자 식별자
     * @return 생성된 JWT 문자열
     */
    public String generateToken(Long memberId) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationTime);

        return Jwts.builder()
                .setSubject(String.valueOf(memberId)) // 사용자 ID 저장
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .signWith(key, SignatureAlgorithm.HS256) // 서명 알고리즘 및 키 지정
                .compact();
    }

    /**
     * 토큰에서 사용자 ID 추출
     */
    public Long getMemberIdFromToken(String token) {
        return Long.parseLong(Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody()
                .getSubject());
    }

    /**
     * 토큰에서 Role 추출
     */
    public String getRoleFromToken(String token){
        return (String) Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody()
                .get("role");
    }

    public List<SimpleGrantedAuthority> getAuthorities(String role) {
        String authority = role != null ? role : "ROLE_USER"; // 기본값 설정
        return List.of(new SimpleGrantedAuthority(authority));
    }

    /**
     * 토큰 유효성 검증
     */
    public boolean validateToken(String token) {
        try {
            Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token);
            return true;
        } catch (ExpiredJwtException e) {
            System.out.println("만료된 JWT 토큰입니다.");
        } catch (UnsupportedJwtException e) {
            System.out.println("지원하지 않는 JWT 토큰입니다.");
        } catch (MalformedJwtException e) {
            System.out.println("잘못된 JWT 서명입니다.");
        } catch (IllegalArgumentException e) {
            System.out.println("JWT claims 문자열이 비었습니다.");
        } catch (SecurityException e) {
            System.out.println("JWT 서명 검증에 실패했습니다.");
        }
        return false;
    }

    public String resolveTokenFromCookie(HttpServletRequest request) {
        if (request.getCookies() == null) return null;

        for (Cookie cookie : request.getCookies()) {
            if ("accessToken".equals(cookie.getName())) {
                String value = cookie.getValue();
                return value.startsWith("Bearer ") ? value.substring(7) : value;
            }
        }
        return null;
    }
}
