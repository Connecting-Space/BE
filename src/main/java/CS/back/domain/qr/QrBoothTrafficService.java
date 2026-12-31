package CS.back.domain.qr;

import static CS.back.domain.analytics.service.AnalyticsSessionAggregator.VISITOR_SESSION_TIMEOUT_MINUTES;
import static CS.back.domain.qr.QrBoothTrafficRepository.WHOLE_PERIOD;

import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import CS.back.global.util.AnalyticsDateTimeSupport;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Aggregates dedicated booth QR visits for the event, independently of on-screen booth views. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QrBoothTrafficService {
    private final QrBoothTrafficRepository traffic;

    public record Report(long uniqueVisitors, long sessions, long multiBoothSessions,
                         List<Stop> booths, List<Path> paths, List<Move> transitions) {}
    public record Hourly(int hour, long uniqueVisitors, long unidentifiedVisits, long sessions, long multiBoothSessions,
                         List<Stop> booths, List<Path> paths, List<Move> transitions) {}
    public record Summary(Report traffic, List<Hourly> hourly) {}
    public record Stop(Long boothId, long scans, long uniqueVisitors, long visits, long firstVisits) {}
    public record Path(List<Long> boothIds, long count, boolean truncated) {}
    public record Move(Long fromBoothId, Long toBoothId, long count) {}

    public Report report(Long eventId, LocalDate from, LocalDate to) {
        return summary(eventId, from, to).traffic();
    }

    public Summary summary(Long eventId, LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from) || to.isAfter(from.plusDays(365))) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "조회 기간은 1~366일입니다.");
        }
        var start = AnalyticsDateTimeSupport.kstDayToUtcRange(from).sinceInclusive();
        var end = AnalyticsDateTimeSupport.kstDayToUtcRange(to).untilExclusive();
        var buckets = new HashMap<Integer, Bucket>();
        var overall = new Bucket();
        buckets.put(WHOLE_PERIOD, overall);
        for (var scan : traffic.scans(eventId, start, end)) {
            buckets.computeIfAbsent(scan.getUtcHour(), hour -> new Bucket()).scans.add(scan);
        }
        for (var audience : traffic.audience(eventId, start, end)) {
            var bucket = buckets.get(audience.getUtcHour());
            bucket.visitors = audience.getVisitors();
            bucket.unidentified = audience.getUnidentified();
        }
        if (overall.visitors > 0) {
            for (var edge : traffic.edges(eventId, start, end, VISITOR_SESSION_TIMEOUT_MINUTES)) {
                buckets.get(edge.getUtcHour()).add(edge);
                overall.add(edge);
            }
            if (!overall.moves.isEmpty()) {
                for (var route : traffic.routes(eventId, start, end, VISITOR_SESSION_TIMEOUT_MINUTES, QrJourney.MAX_STEPS)) {
                    buckets.get(route.getUtcHour()).add(route);
                }
            }
        }
        buckets.remove(WHOLE_PERIOD);
        var hourly = buckets.entrySet().stream()
                .map(e -> e.getValue().hourly(AnalyticsDateTimeSupport.kstHour(start.withHour(e.getKey()))))
                .sorted(Comparator.comparingInt(Hourly::hour)).toList();
        return new Summary(overall.result(), hourly);
    }

    private record Direction(Long from, Long to) {}

    private static class Bucket {
        private final List<QrBoothTrafficRepository.Scans> scans = new ArrayList<>();
        private final Map<Long, Long> arrivals = new HashMap<>();
        private final Map<Long, Long> first = new HashMap<>();
        private final Map<Direction, Long> moves = new HashMap<>();
        private final List<Path> paths = new ArrayList<>();
        private long visitors;
        private long unidentified;
        private long sessions;
        private long multi;

        void add(QrBoothTrafficRepository.Edge edge) {
            arrivals.merge(edge.getDestination(), edge.getVisits(), Long::sum);
            if (edge.getOrigin() == null) {
                first.merge(edge.getDestination(), edge.getVisits(), Long::sum);
                sessions += edge.getVisits();
            } else {
                moves.merge(new Direction(edge.getOrigin(), edge.getDestination()), edge.getVisits(), Long::sum);
            }
        }

        void add(QrBoothTrafficRepository.Route route) {
            // An hour may contain continuation segments in addition to genuine session starts.
            sessions = route.getTotalSessions();
            multi = route.getMultiSessions();
            if (multi > 0) {
                paths.add(new Path(Arrays.stream(route.getSteps().split(",")).map(Long::valueOf).toList(),
                        route.getPathCount(), route.getOverflow() != 0));
            }
        }

        Report result() {
            var booths = scans.stream()
                    .map(s -> new Stop(s.getBoothId(), s.getScans(), s.getVisitors(),
                            arrivals.getOrDefault(s.getBoothId(), 0L), first.getOrDefault(s.getBoothId(), 0L)))
                    .sorted(Comparator.comparingLong(Stop::visits).reversed().thenComparingLong(Stop::boothId))
                    .toList();
            var transitions = moves.entrySet().stream()
                    .map(e -> new Move(e.getKey().from(), e.getKey().to(), e.getValue()))
                    .sorted(Comparator.comparingLong(Move::count).reversed()
                            .thenComparingLong(Move::fromBoothId).thenComparingLong(Move::toBoothId))
                    .toList();
            return new Report(visitors, sessions, multi, booths, List.copyOf(paths), transitions);
        }

        Hourly hourly(int hour) {
            var report = result();
            return new Hourly(hour, visitors, unidentified, sessions, multi, report.booths(), report.paths(),
                    report.transitions());
        }
    }
}
