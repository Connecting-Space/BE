package CS.back.global.visitor;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class VisitorIdFilter extends HttpFilter {

    private final VisitorIdService visitorIdService;

    public VisitorIdFilter(VisitorIdService visitorIdService) {
        this.visitorIdService = visitorIdService;
    }

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws IOException, ServletException {
        // Check cookie
        String cookieName = "VISITOR_ID";
        Cookie[] cookies = req.getCookies();
        String visitorId = null;
        String signature = null;
        if (cookies != null) {
            for (Cookie c : cookies) {
                if (cookieName.equals(c.getName())) {
                    String[] parts = c.getValue().split(":");
                    if (parts.length == 2) {
                        visitorId = parts[0];
                        signature = parts[1];
                    }
                    break;
                }
            }
        }

        boolean valid = visitorId != null && signature != null && visitorIdService.verify(visitorId, signature);
        if (!valid) {
            visitorId = visitorIdService.generateVisitorId();
            signature = visitorIdService.sign(visitorId);
            String cookieValue = visitorId + ":" + signature;
            ResponseCookie rc = ResponseCookie.from(cookieName, cookieValue)
                    .path("/")
                    .httpOnly(true)
                    .secure(false)
                    .sameSite("Lax")
                    .maxAge(60L * 60L * 24L * 365L) // 1 year
                    .build();
            res.addHeader("Set-Cookie", rc.toString());
        }
        chain.doFilter(req, res);
    }
}

