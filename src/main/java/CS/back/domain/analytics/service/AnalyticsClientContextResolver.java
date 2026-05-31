package CS.back.domain.analytics.service;

import CS.back.domain.analytics.entity.AnalyticsDeviceType;
import CS.back.global.security.ratelimit.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AnalyticsClientContextResolver {

    private static final int MAX_IP_LEN = 45;

    public AnalyticsClientContext resolve(HttpServletRequest request, String deviceTypeHint) {
        String ip = truncateIp(ClientIpResolver.resolve(request));
        AnalyticsDeviceType device = resolveDeviceType(request, deviceTypeHint);
        return new AnalyticsClientContext(ip, device);
    }

    private AnalyticsDeviceType resolveDeviceType(HttpServletRequest request, String deviceTypeHint) {
        AnalyticsDeviceType fromHint = parseDeviceTypeHint(deviceTypeHint);
        if (fromHint != null) {
            return fromHint;
        }
        return parseUserAgent(request != null ? request.getHeader("User-Agent") : null);
    }

    private AnalyticsDeviceType parseDeviceTypeHint(String hint) {
        if (!StringUtils.hasText(hint)) {
            return null;
        }
        try {
            return AnalyticsDeviceType.valueOf(hint.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    static AnalyticsDeviceType parseUserAgent(String userAgent) {
        if (!StringUtils.hasText(userAgent)) {
            return AnalyticsDeviceType.UNKNOWN;
        }
        String ua = userAgent;
        if (ua.matches("(?i).*(iPad|Tablet|PlayBook|Silk).*")
                || (ua.contains("Android") && !ua.matches("(?i).*Mobile.*"))) {
            return AnalyticsDeviceType.TABLET;
        }
        if (ua.matches("(?i).*(Mobi|Android|iPhone|iPod|BlackBerry|IEMobile|Opera Mini).*")) {
            return AnalyticsDeviceType.MOBILE;
        }
        return AnalyticsDeviceType.DESKTOP;
    }

    private String truncateIp(String ip) {
        if (!StringUtils.hasText(ip)) {
            return null;
        }
        String trimmed = ip.trim();
        return trimmed.length() > MAX_IP_LEN ? trimmed.substring(0, MAX_IP_LEN) : trimmed;
    }
}
