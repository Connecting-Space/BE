package CS.back.domain.qr;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Visit counts, independent of the distinct browser counts in the rest of the report. */
public record QrJourney(long viewedVisits, long multiBoothVisits, List<FirstBooth> firstBooths,
                        List<Path> paths, List<NextQr> nextQr) {
    static final int MAX_STEPS = 8;
    private static final int MAX_PATHS = 5;

    public record FirstBooth(long boothId, long count) {}
    public record Path(List<Long> boothIds, long count, boolean truncated) {}
    public record NextQr(String code, long count) {}

    static class Accumulator {
        private long viewed;
        private long multi;
        private final Map<Long, Long> first = new HashMap<>();
        private final List<Path> paths = new ArrayList<>();
        private final List<NextQr> next = new ArrayList<>();

        // Queries return groups in descending frequency order within each QR.
        void add(QrActionRepository.Route route) {
            String[] steps = route.getSteps().split(",");
            long visits = route.getVisits();
            viewed += visits;
            first.merge(Long.valueOf(steps[0]), visits, Long::sum);
            if (steps.length > 1) {
                multi += visits;
                if (paths.size() < MAX_PATHS) {
                    paths.add(new Path(Arrays.stream(steps).map(Long::valueOf).toList(),
                            visits, route.getOverflow() != 0));
                }
            }
        }

        void add(QrVisitRepository.Transition transition) {
            next.add(new NextQr(transition.getNextCode(), transition.getVisits()));
        }

        QrJourney result() {
            var firstBooths = first.entrySet().stream().map(e -> new FirstBooth(e.getKey(), e.getValue()))
                    .sorted(Comparator.comparingLong(FirstBooth::count).reversed().thenComparingLong(FirstBooth::boothId))
                    .toList();
            return new QrJourney(viewed, multi, firstBooths, List.copyOf(paths), List.copyOf(next));
        }
    }
}
