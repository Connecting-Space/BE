package CS.back.domain.analytics.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsDeviceType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.service.BoothSessionViewService;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.service.EventSessionViewService;
import CS.back.global.security.ratelimit.ClientIpResolver;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AnalyticsLogService {

    private static final String VISITOR_HEADER = "X-Visitor-Id";
    private static final String VISITOR_COOKIE = "VISITOR_ID";

    private final AnalyticsLogRepository analyticsLogRepository;
    private final BoothSessionViewService boothSessionViewService;
    private final BoothRepository boothRepository;
    private final EventRepository eventRepository;
    private final EventSessionViewService eventSessionViewService;
    private final AnalyticsClientContextResolver clientContextResolver;

    /** 회원 인증·부스 운영 등 감사 로그 (actorKey = M:{memberId}) */
    @Transactional
    public void trackMemberAction(
            Long memberId,
            AnalyticsActionType actionType,
            Long eventId,
            Long boothId,
            String targetKey,
            HttpServletRequest request) {
        if (memberId == null) {
            return;
        }
        AnalyticsLog log = new AnalyticsLog();
        log.setEventId(eventId);
        log.setBoothId(boothId);
        log.setMemberId(memberId);
        log.setVisitorUuid(request != null ? resolveVisitorUuid(null, request) : null);
        log.setActionType(actionType);
        log.setTargetKey(normalize(targetKey));
        log.setActorKey("M:" + memberId);
        applyClientContext(log, request, null);
        analyticsLogRepository.save(log);
    }

    @Transactional
    public void track(
            Long eventId,
            Long boothId,
            Long memberId,
            String visitorUuid,
            AnalyticsActionType actionType,
            String targetKey,
            HttpServletRequest request) {
        AnalyticsLog log = new AnalyticsLog();
        log.setEventId(eventId);
        log.setBoothId(boothId);
        log.setMemberId(memberId);
        log.setVisitorUuid(normalize(visitorUuid));
        log.setActionType(actionType);
        log.setTargetKey(normalize(targetKey));
        log.setActorKey(resolveActorKey(memberId, normalize(visitorUuid), request));
        applyClientContext(log, request, null);
        analyticsLogRepository.save(log);
        if (actionType == AnalyticsActionType.BOOTH_VIEW && boothId != null) {
            boothRepository.incrementViewCount(boothId);
            boothRepository.increaseVisitorsCount(boothId);
            boothSessionViewService.recordBoothViewIfNewSession(log);
        }
        if (actionType == AnalyticsActionType.EVENT_VIEW && eventId != null) {
            eventRepository.incrementViewCount(eventId);
        }
        if (eventId != null) {
            eventSessionViewService.recordEventViewIfNewSession(log);
        }
    }

    /** track POST enqueue 전 컨트롤러에서 actorKey·클라이언트 컨텍스트를 미리 계산할 때 사용 */
    public String resolveActorKeyForTrack(Long memberId, String visitorUuid, HttpServletRequest request) {
        return resolveActorKey(memberId, normalize(visitorUuid), request);
    }

    public AnalyticsClientContext resolveClientContext(HttpServletRequest request, String deviceTypeHint) {
        if (request == null) {
            return new AnalyticsClientContext(null, AnalyticsDeviceType.UNKNOWN);
        }
        return clientContextResolver.resolve(request, deviceTypeHint);
    }

    public String resolveVisitorUuid(String providedVisitorUuid, HttpServletRequest request) {
        String normalized = normalize(providedVisitorUuid);
        if (normalized != null) {
            return normalized;
        }

        String fromHeader = normalize(request.getHeader(VISITOR_HEADER));
        if (fromHeader != null) {
            return fromHeader;
        }

        String fromCookie = extractVisitorFromCookie(request);
        if (fromCookie != null) {
            return fromCookie;
        }

        return null;
    }

    @Transactional
    public int mergeAnonymousVisitorToMember(Long memberId, String visitorUuid) {
        String normalizedVisitorUuid = normalize(visitorUuid);
        if (memberId == null || normalizedVisitorUuid == null) {
            return 0;
        }
        return analyticsLogRepository.mergeVisitorLogsToMember(
                memberId, "M:" + memberId, normalizedVisitorUuid);
    }

    private String resolveActorKey(Long memberId, String visitorUuid, HttpServletRequest request) {
        if (memberId != null) {
            return "M:" + memberId;
        }
        if (visitorUuid != null) {
            return "V:" + visitorUuid;
        }
        String ip = normalize(ClientIpResolver.resolve(request));
        String ua = normalize(request.getHeader("User-Agent"));
        return "G:" + sha256((ip == null ? "" : ip) + "|" + (ua == null ? "" : ua));
    }

    private void applyClientContext(AnalyticsLog log, HttpServletRequest request, String deviceTypeHint) {
        AnalyticsClientContext ctx = resolveClientContext(request, deviceTypeHint);
        log.setClientIp(ctx.clientIp());
        log.setDeviceType(ctx.deviceType());
    }

    public void applyClientContext(AnalyticsLog log, AnalyticsClientContext context) {
        if (log == null || context == null) {
            return;
        }
        log.setClientIp(context.clientIp());
        log.setDeviceType(context.deviceType());
    }

    private String sha256(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String extractVisitorFromCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (!VISITOR_COOKIE.equals(cookie.getName())) {
                continue;
            }
            String raw = normalize(cookie.getValue());
            if (raw == null) {
                return null;
            }
            int delim = raw.indexOf(':');
            if (delim > 0) {
                return normalize(raw.substring(0, delim));
            }
            return raw;
        }
        return null;
    }
}
