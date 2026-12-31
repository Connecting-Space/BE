package CS.back.domain.qr;

import static org.assertj.core.api.Assertions.assertThat;

import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.Status;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.global.visitor.VisitorIdService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest(showSql = false, properties = {"spring.test.database.replace=ANY", "spring.jpa.hibernate.ddl-auto=create-drop", "spring.sql.init.mode=never"})
@Import({QrService.class, EventBoothLinks.class, ReactFlowMapLayoutPatcher.class, ObjectMapper.class, VisitorIdService.class})
class QrJourneyTest {
    private static final LocalDate DAY = LocalDate.of(2026, 5, 2);
    private static final LocalDateTime START = LocalDateTime.parse("2026-05-01T15:00");
    @Autowired QrService service;
    @Autowired QrPlacementRepository placements;
    @Autowired QrVisitRepository visits;
    @Autowired QrActionRepository actions;
    @Autowired EventRepository events;
    QrPlacement gate, lobby, exit;

    private Event event() {
        return events.save(Event.builder().title("Expo").description("demo").location("Seoul")
                .startDate(START).endDate(START.plusDays(1)).status(Status.ONGOING).build());
    }

    @BeforeEach
    void setUp() {
        Event event = event();
        gate = placements.save(new QrPlacement(event, "Gate"));
        lobby = placements.save(new QrPlacement(event, "Lobby"));
        exit = placements.save(new QrPlacement(event, "Exit"));
    }

    private QrVisit visit(QrPlacement qr, String browser, LocalDateTime time, long... booths) {
        var visit = visits.save(new QrVisit(qr, time, browser));
        for (long booth : booths) {
            actions.save(new QrAction(visit, booth, QrActionType.BOOTH_VIEW, time.plusMinutes(1)));
        }
        return visit;
    }

    private QrJourney journey(QrPlacement qr) {
        return service.report(qr.getEvent().getId(), DAY, DAY).stream()
                .filter(row -> row.code().equals(qr.getCode())).findFirst().orElseThrow().journey();
    }

    @Test
    void compressesConsecutiveBoothViewsOnlyAndNeverStitchesSeparateVisits() {
        visit(gate, "one", START, 3, 3, 1, 3);
        visit(gate, "one", START.plusMinutes(1), 3, 1, 1, 3);
        visit(gate, "one", START.plusMinutes(2), 4, 4);
        var v = visit(gate, "two", START.plusDays(1).minusSeconds(5), 7);
        actions.save(new QrAction(v, 7L, QrActionType.SHARE, v.getVisitedAt().plusSeconds(2)));
        actions.save(new QrAction(v, 4L, QrActionType.BOOTH_VIEW, v.getVisitedAt().plusSeconds(3)));
        visit(gate, "three", START);
        visit(lobby, "two", START, 1, 2);
        visit(gate, null, START, 1, 2);
        visit(gate, "one", START.minusSeconds(1), 1, 2);
        visit(gate, "one", START.plusDays(1), 1, 2);

        var result = journey(gate);
        assertThat(result.viewedVisits()).isEqualTo(4);
        assertThat(result.multiBoothVisits()).isEqualTo(3);
        assertThat(result.firstBooths()).containsExactly(
                new QrJourney.FirstBooth(3L, 2), new QrJourney.FirstBooth(4L, 2));
        assertThat(result.paths()).containsExactly(
                new QrJourney.Path(List.of(3L, 1L, 3L), 2, false),
                new QrJourney.Path(List.of(4L, 7L), 1, false));
        assertThat(journey(exit)).isEqualTo(new QrJourney(0, 0, List.of(), List.of(), List.of()));
    }

    @Test
    void ranksMultiBoothPathsAndPreservesTotalsBeyondDisplayLimits() {
        for (int i = 0; i < 7; i++) {
            visit(gate, "same", START, 1, 2, 3, 4, 5, 6, 7, 8, i + 9);
        }
        visit(gate, "same", START, 1, 2, 3, 4, 5, 6, 7, 8);
        for (int i = 0; i < 5; i++) {
            visit(gate, "same", START, 3, 10 + i);
        }
        var result = journey(gate);
        assertThat(result.paths()).hasSize(5);
        assertThat(result.multiBoothVisits()).isEqualTo(13);
        assertThat(result.firstBooths()).containsExactly(
                new QrJourney.FirstBooth(1L, 8), new QrJourney.FirstBooth(3L, 5));
        List<Long> prefix = List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);
        assertThat(result.paths().getFirst()).isEqualTo(new QrJourney.Path(prefix, 7, true));
        assertThat(result.paths()).contains(new QrJourney.Path(prefix, 1, false));
    }

    @Test
    void countsOnlyAdjacentQrChangesWithinThirtyMinutesOfAnInRangeEntry() {
        visit(gate, "a", START);
        visit(gate, "a", START);
        visit(lobby, "a", START);
        visit(exit, "a", START);
        visit(gate, "b", START);
        visit(exit, "b", START.plusMinutes(30));
        visit(gate, "c", START);
        visit(exit, "c", START.plusMinutes(30).minusSeconds(1));
        visit(gate, "d", START.plusDays(1).minusSeconds(5));
        visit(lobby, "d", START.plusDays(1));
        visit(exit, "d", START.plusDays(1).plusSeconds(1));
        visit(gate, "e", START.minusSeconds(1));
        visit(exit, "e", START);
        visit(gate, "f", START);
        visit(placements.save(new QrPlacement(event(), "Other event")), "f", START);
        visit(gate, null, START);
        visit(lobby, null, START);

        assertThat(journey(gate).nextQr()).containsExactly(
                new QrJourney.NextQr(lobby.getCode(), 2), new QrJourney.NextQr(exit.getCode(), 1));
        assertThat(journey(lobby).nextQr()).containsExactly(new QrJourney.NextQr(exit.getCode(), 1));
        assertThat(journey(exit).nextQr()).isEmpty();
    }
}
