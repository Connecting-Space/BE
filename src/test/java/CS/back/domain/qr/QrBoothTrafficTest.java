package CS.back.domain.qr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.Status;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.qr.QrBoothTrafficService.Move;
import CS.back.domain.qr.QrBoothTrafficService.Path;
import CS.back.domain.qr.QrBoothTrafficService.Stop;
import CS.back.global.exception.ApiException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest(showSql = false, properties = {"spring.test.database.replace=ANY", "spring.jpa.hibernate.ddl-auto=create-drop", "spring.sql.init.mode=never"})
@Import(QrBoothTrafficService.class)
class QrBoothTrafficTest {
    private static final LocalDate DAY = LocalDate.of(2026, 5, 2);
    private static final LocalDateTime START = LocalDateTime.parse("2026-05-01T15:00");
    @Autowired QrBoothTrafficService traffic;
    @Autowired QrPlacementRepository placements;
    @Autowired QrVisitRepository visits;
    @Autowired QrActionRepository actions;
    @Autowired EventRepository events;
    private Event event;
    private QrPlacement a, b, c, gate;

    private Event event() {
        return events.save(Event.builder().title("Expo").description("demo").location("Seoul")
                .startDate(START).endDate(START.plusDays(1)).status(Status.ONGOING).build());
    }

    @BeforeEach
    void setUp() {
        event = event();
        a = placements.save(new QrPlacement(event, "A", 1L));
        b = placements.save(new QrPlacement(event, "B", 2L));
        c = placements.save(new QrPlacement(event, "C", 3L));
        gate = placements.save(new QrPlacement(event, "Gate"));
    }

    private QrVisit open(QrPlacement qr, String browser, long minutes) {
        return visits.save(new QrVisit(qr, START.plusMinutes(minutes), browser));
    }

    @Test
    void ignoresRegularQrAndScreenViewsAndDoesNotMergeDifferentBrowsers() {
        open(a, "one", 0);
        open(a, "one", 0);
        var regular = open(gate, "one", 10);
        actions.save(new QrAction(regular, 3L, QrActionType.BOOTH_VIEW, START.plusMinutes(11)));
        open(c, null, 11);
        open(b, "one", 29);
        open(a, "one", 30);
        open(a, "two", 32);
        open(b, "two", 34);
        open(gate, "three", 33);

        var result = traffic.report(event.getId(), DAY, DAY);
        assertThat(result.uniqueVisitors()).isEqualTo(2);
        assertThat(result.sessions()).isEqualTo(2);
        assertThat(result.multiBoothSessions()).isEqualTo(2);
        assertThat(result.booths()).containsExactly(
                new Stop(1L, 4, 2, 3, 2), new Stop(2L, 2, 2, 2, 0), new Stop(3L, 1, 0, 0, 0));
        assertThat(result.transitions()).containsExactly(new Move(1L, 2L, 2), new Move(2L, 1L, 1));
        assertThat(result.paths()).containsExactlyInAnyOrder(
                new Path(List.of(1L, 2L, 1L), 1, false), new Path(List.of(1L, 2L), 1, false));
    }

    @Test
    void inactivityUsesPreviousBoothScanEvenWhenItWasARepeat() {
        open(a, "one", 0);
        open(a, "one", 29);
        open(b, "one", 58);
        open(b, "one", 88);
        open(a, "one", 118);
        open(gate, "one", 130);
        open(b, "one", 148);
        var result = traffic.report(event.getId(), DAY, DAY);
        assertThat(result.uniqueVisitors()).isOne();
        assertThat(result.sessions()).isEqualTo(4);
        assertThat(result.multiBoothSessions()).isOne();
        assertThat(result.booths()).containsExactly(
                new Stop(2L, 3, 1, 3, 2), new Stop(1L, 3, 1, 2, 2), new Stop(3L, 0, 0, 0, 0));
        assertThat(result.transitions()).containsExactly(new Move(1L, 2L, 1));
        assertThat(result.paths()).containsExactly(new Path(List.of(1L, 2L), 1, false));
    }

    @Test
    void restrictsBothEndsToSelectedEventAndKoreanDates() {
        open(c, "one", -1);
        open(b, "one", 0);
        open(placements.save(new QrPlacement(event(), "Other", 3L)), "one", 1);
        open(a, "one", 1439);
        open(c, "one", 1440);
        var result = traffic.report(event.getId(), DAY, DAY);
        assertThat(result.sessions()).isEqualTo(2);
        assertThat(result.multiBoothSessions()).isZero();
        assertThat(result.paths()).isEmpty();
        assertThat(result.transitions()).isEmpty();
        assertThat(result.booths()).containsExactly(
                new Stop(1L, 1, 1, 1, 1), new Stop(2L, 1, 1, 1, 1), new Stop(3L, 0, 0, 0, 0));
        assertThat(traffic.report(event.getId(), DAY, DAY.plusDays(1)).paths())
                .containsExactly(new Path(List.of(1L, 3L), 1, false));
    }

    @Test
    void ranksOnlyFivePathsButKeepsEveryTransitionAndMultiBoothSession() {
        for (int i = 0; i < 3; i++) {
            for (var booth : List.of(a, b, a, b, a, b, a, b)) open(booth, "same-time-" + i, 0);
            if (i < 2) open(c, "same-time-" + i, 0);
        }
        for (int i = 0; i < 6; i++) {
            open(c, "other-" + i, 1);
            open(placements.save(new QrPlacement(event, "side-" + i, 100L + i)), "other-" + i, 2);
        }
        var result = traffic.report(event.getId(), DAY, DAY);
        assertThat(result.multiBoothSessions()).isEqualTo(9);
        assertThat(result.paths()).hasSize(5);
        var prefix = List.of(1L, 2L, 1L, 2L, 1L, 2L, 1L, 2L);
        assertThat(result.paths().getFirst()).isEqualTo(new Path(prefix, 2, true));
        assertThat(result.paths()).contains(new Path(prefix, 1, false));
        assertThat(result.transitions()).hasSize(9)
                .contains(new Move(1L, 2L, 12), new Move(2L, 1L, 9), new Move(2L, 3L, 2));
    }

    @Test
    void attributesEachMoveToTheArrivalHourWithoutCountingThePriorBoothTwice() {
        open(a, "one", 10 * 60 + 58);
        open(b, "one", 11 * 60 + 3);
        open(c, "one", 11 * 60 + 5);
        var result = traffic.summary(event.getId(), DAY, DAY);
        assertThat(result.traffic().sessions()).isOne();
        assertThat(result.hourly()).extracting(QrBoothTrafficService.Hourly::hour).containsExactly(10, 11);
        var ten = result.hourly().getFirst();
        assertThat(ten.sessions()).isOne();
        assertThat(ten.multiBoothSessions()).isZero();
        assertThat(ten.booths()).containsExactly(new Stop(1L, 1, 1, 1, 1));
        assertThat(ten.transitions()).isEmpty();
        assertThat(ten.paths()).isEmpty();
        var eleven = result.hourly().getLast();
        assertThat(eleven.sessions()).isOne();
        assertThat(eleven.uniqueVisitors()).isOne();
        assertThat(eleven.multiBoothSessions()).isOne();
        assertThat(eleven.booths()).containsExactly(new Stop(2L, 1, 1, 1, 0), new Stop(3L, 1, 1, 1, 0));
        assertThat(eleven.paths()).containsExactly(new Path(List.of(1L, 2L, 3L), 1, false));
        assertThat(eleven.transitions()).containsExactly(new Move(1L, 2L, 1), new Move(2L, 3L, 1));
    }

    @Test
    void repeatsAndUnidentifiedOpensDoNotManufactureHourlyStops() {
        open(a, "one", 58);
        open(a, "one", 60);
        open(c, null, 61);
        open(a, null, 120);
        open(gate, "regular", 180);
        open(b, "one", 240);
        var result = traffic.summary(event.getId(), DAY, DAY);
        assertThat(result.hourly()).extracting(QrBoothTrafficService.Hourly::hour).containsExactly(0, 1, 2, 4);
        var repeats = result.hourly().get(1);
        assertThat(repeats.uniqueVisitors()).isOne();
        assertThat(repeats.unidentifiedVisits()).isOne();
        assertThat(repeats.sessions()).isZero();
        assertThat(repeats.booths()).containsExactly(new Stop(1L, 1, 1, 0, 0), new Stop(3L, 1, 0, 0, 0));
        var unknown = result.hourly().get(2);
        assertThat(unknown.unidentifiedVisits()).isOne();
        assertThat(unknown.uniqueVisitors()).isZero();
        assertThat(unknown.sessions()).isZero();
        assertThat(result.hourly().getLast().booths()).containsExactly(new Stop(2L, 1, 1, 1, 1));
    }

    @Test
    void aggregatesTheSameHourAcrossDaysWithoutJoiningRoutesEvenInOneLongSession() {
        open(a, "one", 0);
        open(b, "one", 2);
        // Keep the same session alive through the following midnight with repeated scans.
        for (int t = 20; t <= 1440; t += 20) open(b, "one", t);
        open(c, "one", 1442);
        open(a, "one", 1445);
        open(a, "two", 1445);
        var result = traffic.summary(event.getId(), DAY, DAY.plusDays(1));
        assertThat(result.traffic().sessions()).isEqualTo(2);
        assertThat(result.traffic().paths()).containsExactly(new Path(List.of(1L, 2L, 3L, 1L), 1, false));
        var midnight = result.hourly().getFirst();
        assertThat(midnight.hour()).isZero();
        assertThat(midnight.uniqueVisitors()).isEqualTo(2);
        assertThat(midnight.sessions()).isEqualTo(3);
        assertThat(midnight.multiBoothSessions()).isEqualTo(2);
        assertThat(midnight.paths()).containsExactlyInAnyOrder(
                new Path(List.of(1L, 2L), 1, false), new Path(List.of(2L, 3L, 1L), 1, false));
        assertThat(midnight.booths()).contains(new Stop(1L, 3, 2, 3, 2), new Stop(2L, 4, 1, 1, 0));
        assertThat(midnight.transitions()).containsExactlyInAnyOrderElementsOf(result.traffic().transitions());
    }

    @Test
    void hourlyPathLimitIncludesTheIncomingBoothAndKeepsAllTransitions() {
        for (int i = 0; i < 2; i++) {
            String key = "browser-" + i;
            open(a, key, 59);
            for (var booth : List.of(b, a, b, a, b, a, b, c)) open(booth, key, 60);
        }
        for (int i = 0; i < 6; i++) {
            open(c, "other-" + i, 63);
            open(placements.save(new QrPlacement(event, "side-" + i, 100L + i)), "other-" + i, 64);
        }
        var result = traffic.summary(event.getId(), DAY, DAY);
        var hour = result.hourly().getLast();
        assertThat(hour.sessions()).isEqualTo(8);
        assertThat(hour.multiBoothSessions()).isEqualTo(8);
        assertThat(hour.paths()).hasSize(5);
        assertThat(hour.paths().getFirst()).isEqualTo(new Path(List.of(1L, 2L, 1L, 2L, 1L, 2L, 1L, 2L), 2, true));
        assertThat(hour.transitions()).hasSize(9).contains(new Move(2L, 3L, 2));
    }

    @Test
    void unverifiedScansOnlyCountAsOpensAndBadDatesAreRejected() {
        open(b, null, 2);
        open(c, null, 3);
        var result = traffic.report(event.getId(), DAY, DAY);
        assertThat(result.uniqueVisitors()).isZero();
        assertThat(result.sessions()).isZero();
        assertThat(result.multiBoothSessions()).isZero();
        assertThat(result.booths()).containsExactly(
                new Stop(1L, 0, 0, 0, 0), new Stop(2L, 1, 0, 0, 0), new Stop(3L, 1, 0, 0, 0));
        assertThat(result.paths()).isEmpty();
        assertThat(result.transitions()).isEmpty();
        assertThatThrownBy(() -> traffic.report(event.getId(), DAY, DAY.minusDays(1))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> traffic.report(event.getId(), DAY, DAY.plusDays(366))).isInstanceOf(ApiException.class);
    }
}
