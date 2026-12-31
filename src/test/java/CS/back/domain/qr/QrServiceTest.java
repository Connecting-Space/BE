package CS.back.domain.qr;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventBoothSlotAssignment;
import CS.back.domain.event.entity.Status;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.exception.GlobalExceptionHandler;
import CS.back.global.util.AnalyticsDateTimeSupport;
import CS.back.global.visitor.VisitorIdFilter;
import CS.back.global.visitor.VisitorIdService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DataJpaTest(showSql = false, properties = {"spring.test.database.replace=ANY", "spring.jpa.hibernate.ddl-auto=create-drop", "spring.sql.init.mode=never"})
@Import({QrService.class, QrPositionService.class, EventBoothLinks.class, ReactFlowMapLayoutPatcher.class, ObjectMapper.class, VisitorIdService.class})
class QrServiceTest {
    @Autowired QrService service;
    @Autowired QrPositionService positions;
    @Autowired QrPlacementRepository placements;
    @Autowired QrVisitRepository visits;
    @Autowired EventRepository events;
    @Autowired MemberRepository members;
    @Autowired BoothRepository booths;
    @Autowired QrActionRepository actions;
    @Autowired VisitorIdService visitors;
    @Autowired EventBoothSlotAssignmentRepository slots;

    private Long booth(Long eventId, String name) {
        var owner = members.save(Member.builder().name(name).email(name + "@test.org").role(Role.USER).build());
        var booth = new Booth();
        booth.setOwner(owner);
        booth.setName(name);
        booth.setTitle(name);
        booth.setDescription("demo");
        booths.save(booth);
        events.findById(eventId).orElseThrow().addBooth(booth);
        events.flush();
        return booth.getId();
    }

    private Long event() {
        return events.save(Event.builder().title("Expo").description("demo").location("Seoul")
                .startDate(LocalDateTime.now()).endDate(LocalDateTime.now().plusDays(1))
                .status(Status.ONGOING).build()).getId();
    }

    @Test
    void organizerCanPositionAndClearQrWithoutChangingItsLinkOrHistory() {
        var id = event();
        var code = service.create(id, "입구").code();
        service.record(id, code, "browser");
        positions.place(id, code, new QrPositionService.Point(-23.5, 0.0));
        placements.flush();
        var today = AnalyticsDateTimeSupport.todayKst();
        var row = service.report(id, today, today).getFirst();
        assertThat(row.code()).isEqualTo(code);
        assertThat(row.mapX()).isEqualTo(-23.5);
        assertThat(row.mapY()).isZero();
        positions.clear(id, code);
        var cleared = service.report(id, today, today).getFirst();
        assertThat(cleared.mapX()).isNull();
        assertThat(cleared.mapY()).isNull();
        assertThat(cleared.uniqueVisitors()).isOne();
    }

    @Test
    void positionsCannotCrossEventsOrStoreInvalidCoordinates() {
        var id = event();
        var code = service.create(id, "입구").code();
        var other = event();
        assertThatThrownBy(() -> positions.place(other, code, new QrPositionService.Point(3.0, 0.0)))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> positions.clear(other, code)).isInstanceOf(ApiException.class);
        for (Double x : new Double[]{null, Double.NaN, Double.POSITIVE_INFINITY, 1e20}) {
            assertThatThrownBy(() -> positions.place(id, code, new QrPositionService.Point(x, 0.0)))
                    .isInstanceOf(ApiException.class);
        }
    }

    @Test
    void countsKoreanDayWithEmptyPlacementsAndIsolatesEvents() {
        Long id = event();
        var qr = placements.findById(service.create(id, " A ").code()).orElseThrow();
        service.create(id, "B");
        service.create(event(), "C");
        var midnight = LocalDateTime.parse("2026-05-01T15:00");
        for (var time : new LocalDateTime[]{midnight.minusSeconds(1), midnight, midnight.plusMinutes(40),
                midnight.plusHours(23), midnight.plusDays(1)}) {
            visits.save(new QrVisit(qr, time, null));
        }
        var day = LocalDate.parse("2026-05-02");
        var rows = service.report(id, day, day);
        assertThat(rows).extracting(QrService.Row::label).containsExactly("A", "B");
        long[] expected = new long[24];
        expected[0] = 2;
        expected[23] = 1;
        assertThat(rows.getFirst().unidentifiedVisits()).isEqualTo(3);
        assertThat(rows.getFirst().uniqueVisitors()).isZero();
        assertThat(rows.getFirst().hourly()).containsExactly(expected);
        assertThat(rows.getLast().hourly()).containsOnly(0);
    }

    @Test
    void rejectsCrossEventVisit() {
        String code = service.create(event(), "정문").code();
        Long other = event();
        assertThatThrownBy(() -> service.record(other, code, "visitor")).isInstanceOf(ApiException.class);
        assertThat(visits.count()).isZero();
    }

    @Test
    void rejectsInvalidInputs() {
        var day = LocalDate.now();
        assertThatThrownBy(() -> service.create(1L, " ")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.report(1L, day, day.minusDays(1))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.report(1L, day, day.plusDays(366))).isInstanceOf(ApiException.class);
    }

    @Test
    void countsBrowsersPerQrAndPerBoothWithoutDoubleCountingAcrossActions() {
        Long id = event();
        Long a = booth(id, "A");
        Long b = booth(id, "B");
        String gate = service.create(id, "Gate").code();
        String lobby = service.create(id, "Lobby").code();
        for (int i = 0; i < 2; i++) {
            String token = service.record(id, gate, "v1").token();
            service.recordAction(id, token, "v1", a, QrActionType.BOOTH_VIEW);
            service.recordAction(id, token, "v1", a, QrActionType.SHARE);
            service.recordAction(id, token, "v1", b, QrActionType.BOOTH_VIEW);
            service.recordAction(id, token, "v1", b, QrActionType.EXTERNAL_LINK_CLICK);
        }
        var other = service.record(id, gate, "v2");
        service.recordAction(id, other.token(), "v2", a, QrActionType.BOOTH_VIEW);
        service.record(id, gate, "v3");
        service.record(id, lobby, "v1");
        assertThat(service.record(id, gate, null).token()).isNull();

        var day = AnalyticsDateTimeSupport.todayKst();
        var rows = service.report(id, day, day);
        var first = rows.getFirst();
        assertThat(first.uniqueVisitors()).isEqualTo(3);
        assertThat(first.unidentifiedVisits()).isOne();
        assertThat(first.boothViewers()).isEqualTo(2);
        assertThat(first.engagedVisitors()).isOne();
        assertThat(first.booths()).extracting(QrService.BoothStats::title).containsExactly("A", "B");
        assertThat(first.booths().getFirst().actions()).containsExactlyInAnyOrder(
                new QrService.Metric(QrActionType.BOOTH_VIEW, 3, 2, null),
                new QrService.Metric(QrActionType.SHARE, 2, 1, null));
        assertThat(first.booths().getLast().actions()).containsExactlyInAnyOrder(
                new QrService.Metric(QrActionType.BOOTH_VIEW, 2, 1, null),
                new QrService.Metric(QrActionType.EXTERNAL_LINK_CLICK, 2, 1, null));
        assertThat(rows.getLast().uniqueVisitors()).isOne();
        assertThat(rows.getLast().booths()).isEmpty();
    }

    @Test
    void rejectsMismatchedExpiredOrUnviewedActions() {
        Long id = event();
        Long other = event();
        Long local = booth(id, "local");
        Long foreign = booth(other, "foreign");
        var qr = placements.findById(service.create(id, "Door").code()).orElseThrow();
        var token = service.record(id, qr.getCode(), "alice").token();
        var expired = visits.save(new QrVisit(qr, LocalDateTime.now(ZoneOffset.UTC).minusMinutes(31),
                visitors.sign("qr:" + id + ":alice"))).getToken();
        assertThatThrownBy(() -> service.recordAction(id, token, "bob", local, QrActionType.BOOTH_VIEW))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.recordAction(other, token, "alice", foreign, QrActionType.BOOTH_VIEW))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.recordAction(id, token, "alice", foreign, QrActionType.BOOTH_VIEW))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.recordAction(id, expired, "alice", local, QrActionType.BOOTH_VIEW))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.recordAction(id, token, "alice", local, QrActionType.SHARE))
                .isInstanceOf(ApiException.class);
        assertThat(actions.count()).isZero();
        service.recordAction(id, token, "alice", local, QrActionType.BOOTH_VIEW);
        assertThatThrownBy(() -> service.recordAction(id, token, "alice", local, QrActionType.BOOTH_LIKE))
                .isInstanceOf(ApiException.class);
        assertThat(actions.count()).isOne();
    }

    @Test
    void usesEntryDayEvenIfActionHappensAfterMidnight() {
        Long id = event();
        var qr = placements.findById(service.create(id, "Entry").code()).orElseThrow();
        var start = LocalDateTime.parse("2026-05-01T14:58");
        var visit = visits.save(new QrVisit(qr, start, "same-browser"));
        actions.save(new QrAction(visit, 41L, QrActionType.BOOTH_VIEW, start.plusMinutes(3)));
        visits.save(new QrVisit(qr, start.plusHours(2), "same-browser"));
        var day = LocalDate.parse("2026-05-01");
        var dayTwo = day.plusDays(1);
        assertThat(service.report(id, day, day).getFirst().boothViewers()).isOne();
        assertThat(service.report(id, dayTwo, dayTwo).getFirst().boothViewers()).isZero();
        assertThat(service.report(id, day, dayTwo).getFirst().uniqueVisitors()).isOne();
    }

    @Test
    void supportsSlotAndMapOnlyBooths() {
        Long id = event();
        Long source = event();
        Long mapId = booth(source, "map");
        var slotBooth = booths.findById(booth(source, "slot")).orElseThrow();
        Event target = events.findById(id).orElseThrow();
        target.setMapLayout("{\"booths\":[{\"linkedBoothId\":\"" + mapId + "\"}]}");
        var slot = new EventBoothSlotAssignment();
        slot.setEvent(target);
        slot.setLinkedBooth(slotBooth);
        slot.setMember(slotBooth.getOwner());
        slot.setSlotId("slot-1");
        slots.saveAndFlush(slot);

        var token = service.record(id, service.create(id, "Gate").code(), "alice").token();
        service.recordAction(id, token, "alice", slotBooth.getId(), QrActionType.BOOTH_VIEW);
        service.recordAction(id, token, "alice", mapId, QrActionType.BOOTH_VIEW);
        assertThat(actions.count()).isEqualTo(2);
    }

    @Test
    void countsFirstUnconfirmedScanSeparatelyAndDeduplicatesReturnedCookie() throws Exception {
        Long id = event();
        var code = service.create(id, "Gate").code();
        var mvc = MockMvcBuilders.standaloneSetup(new QrController(service, positions))
                .addFilters(new VisitorIdFilter(visitors)).build();
        String path = "/api/analytics/events/" + id + "/qr/" + code;
        var first = mvc.perform(post(path).header("X-Visitor-Id", "client-supplied"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.token").doesNotExist())
                .andReturn().getResponse();
        Cookie issued = first.getCookie("VISITOR_ID");
        assertThat(issued).isNotNull();
        for (int i = 0; i < 2; i++) {
            mvc.perform(post(path).cookie(issued))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.token").isString());
        }
        var day = AnalyticsDateTimeSupport.todayKst();
        var summary = service.report(id, day, day).getFirst();
        assertThat(summary.unidentifiedVisits()).isOne();
        assertThat(summary.uniqueVisitors()).isOne();
        assertThat(visits.count()).isEqualTo(3);
        assertThat(visits.findAll()).extracting(QrVisit::getVisitorKey)
                .doesNotContain(issued.getValue(), issued.getValue().split(":")[0], "client-supplied");
    }

    @Test
    void deletedEventsRejectScansAndCannotIssueCodes() {
        Long id = event();
        var code = service.create(id, "Gate").code();
        events.findById(id).orElseThrow().markAsDeleted();
        assertThatThrownBy(() -> service.record(id, code, "visitor")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.create(id, "Lobby")).isInstanceOf(ApiException.class);
        assertThat(visits.count()).isZero();
    }

    @Test
    void resolvesOnlySignedCookieAndRoutesActionPostToItsOwnHandler() throws Exception {
        Long id = event();
        Long boothId = booth(id, "demo");
        var code = service.create(id, "Gate").code();
        var mvc = MockMvcBuilders.standaloneSetup(new QrController(service, positions))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new VisitorIdFilter(visitors)).build();
        String path = "/api/analytics/events/" + id + "/qr/";
        Cookie cookie = new Cookie("VISITOR_ID", "alice:" + visitors.sign("alice"));
        String result = mvc.perform(post(path + code).cookie(cookie))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.token").isString())
                .andReturn().getResponse().getContentAsString();
        String token = new ObjectMapper().readTree(result).path("data").path("token").asText();
        String body = """
                {"token":"%s","boothId":%d,"type":"BOOTH_VIEW"}
                """.formatted(token, boothId);
        mvc.perform(post(path + "actions").cookie(cookie).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mvc.perform(post(path + "actions").cookie(new Cookie("VISITOR_ID", "alice:invalid"))
                        .header("X-Visitor-Id", "alice").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post(path + "actions").cookie(cookie).contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("BOOTH_VIEW", "MEMBER_LOGIN")))
                .andExpect(status().isBadRequest());
        assertThat(actions.count()).isOne();
    }
}
