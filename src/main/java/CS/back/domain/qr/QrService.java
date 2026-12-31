package CS.back.domain.qr;

import static CS.back.domain.analytics.service.AnalyticsSessionAggregator.VISITOR_SESSION_TIMEOUT_MINUTES;

import CS.back.domain.event.repository.EventRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import CS.back.global.util.AnalyticsDateTimeSupport;
import CS.back.global.visitor.VisitorIdService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class QrService {
    private final EventRepository events;
    private final QrPlacementRepository placements;
    private final QrVisitRepository visits;
    private final QrActionRepository actions;
    private final EventBoothLinks boothLinks;
    private final VisitorIdService visitorIds;

    public record Visit(String token, long expiresAt, Long boothId) {}
    public record Metric(QrActionType type, long count, long uniqueVisitors, Double averageScore) {}
    public record BoothStats(Long boothId, String title, List<Metric> actions) {}
    public record Row(String code, String label, long[] hourly, long uniqueVisitors,
                      long unidentifiedVisits, long boothViewers, long engagedVisitors, List<BoothStats> booths,
                      QrJourney journey, Double mapX, Double mapY, Long boothId, QrSource source) {}
    public record SourceStats(QrSource source, long scans, long uniqueVisitors, long boothViewers,
                              long engagedVisitors) {}

    @Transactional
    public Row create(Long eventId, String label) {
        if (label == null || label.isBlank() || label.length() > 60 || label.chars().anyMatch(Character::isISOControl)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "설치 위치를 1~60자로 입력해 주세요.");
        }
        var event = events.findById(eventId).filter(e -> !e.isDeleted()).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
        try {
            var qr = placements.saveAndFlush(new QrPlacement(event, label.strip()));
            return new Summary(qr).row();
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 등록된 위치입니다.");
        }
    }

    @Transactional
    public Visit record(Long eventId, String code, String visitorId) {
        var qr = placements.findByCodeAndEventId(code, eventId)
                .filter(p -> EventBoothLinks.isPublicEvent(p.getEvent()))
                .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "유효하지 않은 QR입니다."));
        Long destination = qr.destination();
        if (destination != null && !boothLinks.hasActiveBooth(qr.getEvent(), destination)) {
            throw new ApiException(ErrorCode.BOOTH_NOT_FOUND, "현재 이 행사에 연결되지 않은 부스입니다.");
        }
        var now = LocalDateTime.now(ZoneOffset.UTC);
        String key = visitorId == null ? null : visitorKey(eventId, visitorId);
        var visit = visits.save(new QrVisit(qr, now, key));
        return new Visit(visit.getToken(), now.plusMinutes(VISITOR_SESSION_TIMEOUT_MINUTES)
                .toInstant(ZoneOffset.UTC).toEpochMilli(), destination);
    }

    // Use only a signed cookie returned by the browser. Never infer an identity
    // from a user-supplied header or from an unconfirmed Set-Cookie response.
    String verifiedVisitor(String cookie) {
        if (cookie == null) return null;
        int delimiter = cookie.indexOf(':');
        if (delimiter < 1 || delimiter > 36) return null;
        String id = cookie.substring(0, delimiter);
        return visitorIds.verify(id, cookie.substring(delimiter + 1)) ? id : null;
    }

    private String visitorKey(Long eventId, String visitorId) {
        return visitorIds.sign("qr:" + eventId + ":" + visitorId);
    }

    @Transactional
    public void recordAction(Long eventId, String token, String visitorId, Long boothId,
                             QrActionType type) {
        if (visitorId == null || type.isFeedback()) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        var now = LocalDateTime.now(ZoneOffset.UTC);
        var visit = visits.activeVisit(token, eventId, visitorKey(eventId, visitorId),
                        now.minusMinutes(VISITOR_SESSION_TIMEOUT_MINUTES), now)
                .orElseThrow(() -> new ApiException(ErrorCode.FORBIDDEN));

        if (!boothLinks.hasActiveBooth(visit.getPlacement().getEvent(), boothId)) {
            throw new ApiException(ErrorCode.BOOTH_NOT_FOUND);
        }
        if (type != QrActionType.BOOTH_VIEW &&
                !actions.existsByVisitAndBoothIdAndType(visit, boothId, QrActionType.BOOTH_VIEW)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "부스 조회 기록이 없습니다.");
        }
        actions.save(new QrAction(visit, boothId, type, now));
    }

    /** Called after an authenticated rating has been persisted, never by the public action endpoint. */
    @Transactional
    public void recordRating(Long eventId, Long boothId, Long ratingId, String token, String cookie) {
        if (ratingId == null || token == null || token.length() != 36) return;
        String visitorId = verifiedVisitor(cookie);
        if (visitorId == null) return;

        var now = LocalDateTime.now(ZoneOffset.UTC);
        visits.activeVisit(token, eventId, visitorKey(eventId, visitorId),
                        now.minusMinutes(VISITOR_SESSION_TIMEOUT_MINUTES), now)
                .filter(v -> actions.existsByVisitAndBoothIdAndType(v, boothId, QrActionType.BOOTH_VIEW))
                .ifPresent(v -> actions.save(new QrAction(v, boothId, QrActionType.RATING, now, ratingId)));
    }

    @Transactional(readOnly = true)
    public List<Row> report(Long eventId, LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from) || to.isAfter(from.plusDays(365))) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "조회 기간은 1~366일입니다.");
        }
        var start = AnalyticsDateTimeSupport.kstDayToUtcRange(from).sinceInclusive();
        var end = AnalyticsDateTimeSupport.kstDayToUtcRange(to).untilExclusive();
        var rows = new LinkedHashMap<String, Summary>();
        placements.findByEventIdOrderByLabel(eventId).forEach(qr -> rows.put(qr.getCode(), new Summary(qr)));
        for (var bucket : visits.hourly(eventId, start, end)) {
            int hour = AnalyticsDateTimeSupport.kstHour(start.withHour(bucket.getUtcHour()));
            rows.get(bucket.getCode()).hourly[hour] = bucket.getVisits();
        }
        // Counts of distinct browsers cannot be summed across hours, booths or actions.
        visits.audience(eventId, start, end).forEach(a -> rows.get(a.getCode()).audience = a);
        actions.reach(eventId, start, end).forEach(r -> rows.get(r.getCode()).reach = r);
        actions.activity(eventId, start, end).forEach(a -> rows.get(a.getCode()).add(a));
        try (var routes = actions.routes(eventId, start, end, QrJourney.MAX_STEPS)) {
            routes.forEach(route -> rows.get(route.getCode()).journey.add(route));
        }
        visits.transitions(eventId, start, end, end.plusMinutes(VISITOR_SESSION_TIMEOUT_MINUTES),
                VISITOR_SESSION_TIMEOUT_MINUTES).forEach(t -> rows.get(t.getCode()).journey.add(t));
        return rows.values().stream().map(Summary::row).toList();
    }

    // The caller validates dates in the same transaction as the booth traffic query.
    List<SourceStats> sources(Long eventId, LocalDate from, LocalDate to) {
        var start = AnalyticsDateTimeSupport.kstDayToUtcRange(from).sinceInclusive();
        var end = AnalyticsDateTimeSupport.kstDayToUtcRange(to).untilExclusive();
        var result = new EnumMap<QrSource, SourceStats>(QrSource.class);
        for (var source : QrSource.values()) result.put(source, new SourceStats(source, 0, 0, 0, 0));
        for (var row : actions.sourceAudience(eventId, start, end)) {
            var source = QrSource.valueOf(row.getChannel());
            result.put(source, new SourceStats(source, row.getScans(), row.getVisitors(),
                    row.getViewers(), row.getEngaged()));
        }
        return List.copyOf(result.values());
    }

    @RequiredArgsConstructor
    private static class Summary {
        private final QrPlacement qr;
        private final long[] hourly = new long[24];
        private final Map<Long, BoothStats> booths = new LinkedHashMap<>();
        private final QrJourney.Accumulator journey = new QrJourney.Accumulator();
        private QrVisitRepository.Audience audience;
        private QrActionRepository.Reach reach;

        void add(QrActionRepository.Activity a) {
            booths.computeIfAbsent(a.getBoothId(), id -> new BoothStats(id,
                            a.getTitle() == null ? "삭제된 부스 #" + id : a.getTitle(), new ArrayList<>()))
                    .actions().add(new Metric(a.getActionType(), a.getActions(), a.getVisitors(), a.getAverageScore()));
        }

        Row row() {
            return new Row(qr.getCode(), qr.getLabel(), hourly,
                    audience == null ? 0 : audience.getVisitors(),
                    audience == null ? 0 : audience.getUnidentified(),
                    reach == null ? 0 : reach.getViewers(),
                    reach == null ? 0 : reach.getEngaged(), List.copyOf(booths.values()),
                    journey.result(), qr.getMapX(), qr.getMapY(), qr.destination(), qr.source());
        }
    }
}
