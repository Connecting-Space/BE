package CS.back.domain.qr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import CS.back.global.auth.AuthHelper;
import CS.back.global.auth.EventRoleHelper;
import CS.back.global.exception.ApiException;
import CS.back.global.exception.GlobalExceptionHandler;
import CS.back.global.response.ErrorCode;
import CS.back.global.util.AnalyticsDateTimeSupport;
import CS.back.global.visitor.VisitorIdService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DataJpaTest(showSql = false, properties = {"spring.test.database.replace=ANY", "spring.jpa.hibernate.ddl-auto=create-drop", "spring.sql.init.mode=never"})
@Import({QrBoothService.class, QrService.class, QrBoothTrafficService.class, EventBoothLinks.class,
        ReactFlowMapLayoutPatcher.class, ObjectMapper.class, VisitorIdService.class,
        QrController.class, QrBoothController.class, QrBoothServiceTest.MethodSecurity.class, QrPositionService.class})
class QrBoothServiceTest {
    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurity {}

    @MockitoBean(name = "auth") AuthHelper auth;
    @MockitoBean(name = "eventRoleAuth") EventRoleHelper roles;
    @Autowired QrBoothController controller;
    @Autowired QrController locations;
    @Autowired QrPositionService positions;
    @Autowired QrBoothService service;
    @Autowired QrService qr;
    @Autowired QrPlacementRepository placements;
    @Autowired QrVisitRepository visits;
    @Autowired EventRepository events;
    @Autowired MemberRepository members;
    @Autowired BoothRepository booths;
    @Autowired EventBoothSlotAssignmentRepository slots;
    @Autowired EntityManager em;
    private Event event;
    private Booth robot, car;

    private Event event(String title) {
        return events.save(Event.builder().title(title).description("demo").location("Seoul")
                .startDate(LocalDateTime.now()).endDate(LocalDateTime.now().plusDays(1))
                .status(Status.ONGOING).build());
    }

    private Booth booth(String name) {
        var owner = members.save(Member.builder().name(name).email(name + "@test.org").role(Role.USER).build());
        var booth = new Booth();
        booth.setOwner(owner);
        booth.setName(name);
        booth.setTitle(name);
        booth.setDescription("demo");
        return booths.save(booth);
    }

    @BeforeEach
    void setup() {
        event = event("Expo");
        robot = booth("Robot");
        car = booth("Car");
        event.addBooth(robot);
        event.addBooth(car);
        em.flush();
    }

    private QrBoothService.Report report() {
        var today = AnalyticsDateTimeSupport.todayKst();
        return service.report(event.getId(), today.minusDays(1), today);
    }

    @Test
    void issuanceAndReportingAreRestrictedToThisEventOrganizerOrAdmin() {
        long memberId = 901L;
        long id = event.getId();
        var day = AnalyticsDateTimeSupport.todayKst();
        var request = new QrController.CreateRequest("로비");
        try {
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(memberId, null, List.of()));
            when(roles.hasOrganizerRole(memberId, id + 1)).thenReturn(true);
            assertThatThrownBy(() -> locations.create(memberId, id, request)).isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(() -> controller.issueAll(memberId, id)).isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(() -> controller.report(memberId, id, day, day)).isInstanceOf(AccessDeniedException.class);
            assertThat(placements.count()).isZero();
            when(roles.hasOrganizerRole(memberId, id)).thenReturn(true);
            locations.create(memberId, id, request);
            controller.issueAll(memberId, id);
            assertThat(controller.report(memberId, id, day, day).getData().rows()).hasSize(3);
            when(roles.hasOrganizerRole(memberId, id)).thenReturn(false);
            when(auth.isAdmin(memberId)).thenReturn(true);
            assertThat(controller.report(memberId, id, day, day).getData().rows()).hasSize(3);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void bookletIssuesOnlySelectedWorksAndNeverReusesPhysicalCodesOrPins() {
        var id = event.getId();
        var location = qr.create(id, "책자 #" + robot.getId() + " · " + robot.getTitle());
        var selected = service.issueBooklet(id, List.of(robot.getId())).getFirst();
        assertThat(selected.source()).isEqualTo(QrSource.BOOKLET);
        assertThat(selected.code()).isNotEqualTo(location.code());
        assertThat(placements.count()).isEqualTo(2);
        var physical = service.issue(id, robot.getId()).getFirst();
        assertThat(physical.source()).isEqualTo(QrSource.BOOTH);
        assertThat(physical.code()).isNotEqualTo(selected.code());
        em.flush();
        em.clear();
        var batch = service.issueBooklet(id, List.of(car.getId(), robot.getId()));
        assertThat(batch).extracting(QrBoothService.Code::boothId).containsExactly(car.getId(), robot.getId());
        assertThat(batch.getLast()).isEqualTo(selected);
        assertThat(service.issue(id, null)).contains(physical).doesNotContainAnyElementsOf(batch);
        assertThatThrownBy(() -> positions.place(id, selected.code(), new QrPositionService.Point(2.0, 4.0)))
                .isInstanceOf(ApiException.class);
        assertThat(visits.count()).isZero();
    }

    @Test
    void validatesBookletPayloadAndRequiresOrganizerForThisEvent() throws Exception {
        long memberId = 123L;
        var id = event.getId();
        var request = new QrBoothController.BookletRequest(List.of(robot.getId()));
        var path = "/api/dashboard/events/" + id + "/qr/booklet";
        var mvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        try {
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(memberId, null, List.of()));
            assertThatThrownBy(() -> controller.issueBooklet(memberId, id, request))
                    .isInstanceOf(AccessDeniedException.class);
            when(roles.hasOrganizerRole(memberId, id)).thenReturn(true);
            for (String ids : List.of("[]", "null", "[null]", "[0]", "[-1]", "[1.5]", "[\"1\"]", "[1,1]")) {
                mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"boothIds\":" + ids + "}"))
                        .andExpect(status().isBadRequest());
            }
            assertThat(placements.count()).isZero();
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                            .content(new ObjectMapper().writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].boothId").value(robot.getId()))
                    .andExpect(jsonPath("$.data[0].source").value("BOOKLET"));
            assertThat(placements.count()).isOne();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void rejectsAnEntireInvalidBookletBatchAndRetainsHistoricalRowsAfterUnlinking() {
        var id = event.getId();
        var other = event("Other");
        other.addBooth(car);
        em.flush();
        assertThatThrownBy(() -> service.issueBooklet(other.getId(), List.of(car.getId(), robot.getId())))
                .isInstanceOf(ApiException.class).extracting("errorCode").isEqualTo(ErrorCode.BOOTH_NOT_FOUND);
        assertThat(placements.count()).isZero();
        var code = service.issueBooklet(id, List.of(robot.getId())).getFirst().code();
        assertThat(qr.record(id, code, "reader").boothId()).isEqualTo(robot.getId());
        event.removeBooth(robot);
        em.flush();
        assertThatThrownBy(() -> qr.record(id, code, "reader")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.issueBooklet(id, List.of(robot.getId()))).isInstanceOf(ApiException.class);
        var report = report();
        assertThat(report.rows().getFirst().uniqueVisitors()).isOne();
        assertThat(report.traffic().booths()).isEmpty();
        assertThat(report.hourly()).isEmpty();
    }

    @Test
    void bookletVisitsDeduplicateBySourceAndKeepScreenJourneysOutOfPhysicalTraffic() {
        var id = event.getId();
        var gate = qr.create(id, "입구");
        var a = service.issue(id, robot.getId()).getFirst();
        var b = service.issue(id, car.getId()).getFirst();
        var pages = service.issueBooklet(id, List.of(robot.getId(), car.getId()));
        qr.record(id, gate.code(), "reader");
        qr.record(id, a.code(), "reader");
        for (var page : pages) {
            var visit = qr.record(id, page.code(), "reader");
            assertThat(visit.boothId()).isEqualTo(page.boothId());
            qr.recordAction(id, visit.token(), "reader", car.getId(), QrActionType.BOOTH_VIEW);
            qr.recordAction(id, visit.token(), "reader", car.getId(), QrActionType.SHARE);
            qr.recordAction(id, visit.token(), "reader", robot.getId(), QrActionType.BOOTH_VIEW);
        }
        qr.record(id, pages.getFirst().code(), "extra-reader");
        qr.record(id, pages.getFirst().code(), null);
        qr.record(id, b.code(), "reader");
        var report = report();
        assertThat(report.sources()).containsExactlyInAnyOrder(
                new QrService.SourceStats(QrSource.LOCATION, 1, 1, 0, 0),
                new QrService.SourceStats(QrSource.BOOTH, 2, 1, 0, 0),
                new QrService.SourceStats(QrSource.BOOKLET, 4, 2, 1, 1));
        var rows = report.rows();
        assertThat(rows).filteredOn(r -> r.source() == QrSource.BOOKLET).hasSize(2).allSatisfy(row -> {
            assertThat(row.journey().nextQr()).isEmpty();
            assertThat(row.journey().multiBoothVisits()).isOne();
            assertThat(row.booths()).hasSize(2);
        });
        assertThat(rows.stream().filter(r -> r.code().equals(a.code())).findFirst().orElseThrow()
                .journey().nextQr()).containsExactly(new QrJourney.NextQr(b.code(), 1));
        assertThat(report.traffic().paths()).containsExactly(
                new QrBoothTrafficService.Path(List.of(robot.getId(), car.getId()), 1, false));
        assertThat(report.hourly().stream().flatMap(h -> h.booths().stream())
                .mapToLong(QrBoothTrafficService.Stop::scans).sum()).isEqualTo(2);
        assertThat(report.traffic().uniqueVisitors()).isOne();
    }

    @Test
    void singleAndBatchReprintsKeepTheSameCodesAndNeverRetargetRegularQr() {
        Long eventId = event.getId();
        String label = "부스 #" + robot.getId() + " · " + robot.getTitle();
        var regular = qr.create(eventId, label);
        var single = service.issue(eventId, robot.getId()).getFirst();
        assertThat(single.code()).isNotEqualTo(regular.code());
        var batch = service.issue(eventId, null);
        assertThat(batch).hasSize(2).contains(single);
        assertThat(batch).extracting(QrBoothService.Code::boothId).containsExactlyInAnyOrder(robot.getId(), car.getId());
        robot.setTitle("Robot v2");
        em.flush();
        em.clear();
        assertThat(service.issue(eventId, null)).containsExactlyInAnyOrderElementsOf(batch);
        assertThat(service.issue(eventId, robot.getId())).containsExactly(single);
        assertThat(placements.count()).isEqualTo(3);
        assertThat(placements.findById(single.code()).orElseThrow().getLabel()).isNotEqualTo(label);
        assertThat(placements.findById(regular.code()).orElseThrow().getBoothId()).isNull();
        assertThat(visits.count()).isZero();
    }

    @Test
    void linkedBoothReceivesDifferentCodesPerEventAndRejectsCrossEventAccess() {
        var other = event("Other");
        other.addBooth(robot);
        em.flush();
        var local = service.issue(event.getId(), robot.getId()).getFirst();
        var remote = service.issue(other.getId(), robot.getId()).getFirst();
        assertThat(remote.code()).isNotEqualTo(local.code());
        assertThatThrownBy(() -> qr.record(other.getId(), local.code(), "visitor"))
                .isInstanceOf(ApiException.class).extracting("errorCode").isEqualTo(ErrorCode.BAD_REQUEST);
        assertThatThrownBy(() -> service.issue(other.getId(), car.getId()))
                .isInstanceOf(ApiException.class).extracting("errorCode").isEqualTo(ErrorCode.BOOTH_NOT_FOUND);
        assertThat(visits.count()).isZero();
        assertThat(placements.count()).isEqualTo(2);
    }

    @Test
    void batchIncludesSlotAndMapLinksOnlyOnce() {
        var other = event("Other");
        other.setMapLayout("{\"booths\":[{\"linkedBoothId\":\"" + car.getId()
                + "\"},{\"linkedBoothId\":\"" + robot.getId() + "\"}]}");
        var slot = new EventBoothSlotAssignment();
        slot.setEvent(other);
        slot.setLinkedBooth(robot);
        slot.setMember(robot.getOwner());
        slot.setSlotId("slot-1");
        slots.saveAndFlush(slot);
        var batch = service.issue(other.getId(), null);
        assertThat(batch).extracting(QrBoothService.Code::boothId).containsExactlyInAnyOrder(robot.getId(), car.getId());
        for (var code : batch) {
            assertThat(qr.record(other.getId(), code.code(), "visitor").boothId()).isEqualTo(code.boothId());
        }
    }

    @Test
    void boothDetailsAndRegularQrViewsDoNotCountAsDedicatedBoothVisits() {
        Long eventId = event.getId();
        var first = service.issue(eventId, robot.getId()).getFirst();
        var second = service.issue(eventId, car.getId()).getFirst();
        var gate = qr.record(eventId, qr.create(eventId, "Gate").code(), "browser");
        assertThat(gate.boothId()).isNull();
        qr.recordAction(eventId, gate.token(), "browser", car.getId(), QrActionType.BOOTH_VIEW);
        var robotVisit = qr.record(eventId, first.code(), "browser");
        assertThat(robotVisit.boothId()).isEqualTo(robot.getId());
        qr.recordAction(eventId, robotVisit.token(), "browser", robot.getId(), QrActionType.BOOTH_VIEW);
        qr.recordAction(eventId, robotVisit.token(), "browser", car.getId(), QrActionType.BOOTH_VIEW);
        var report = report();
        var row = report.rows().stream().filter(r -> first.code().equals(r.code())).findFirst().orElseThrow();
        assertThat(row.boothId()).isEqualTo(robot.getId());
        assertThat(row.journey().multiBoothVisits()).isOne();
        assertThat(report.traffic().multiBoothSessions()).isZero();
        assertThat(report.hourly()).hasSize(1);
        assertThat(report.hourly().getFirst().booths()).containsExactly(
                new QrBoothTrafficService.Stop(robot.getId(), 1, 1, 1, 1));
        assertThat(report.traffic().booths()).containsExactlyInAnyOrder(
                new QrBoothTrafficService.Stop(robot.getId(), 1, 1, 1, 1),
                new QrBoothTrafficService.Stop(car.getId(), 0, 0, 0, 0));
        assertThat(qr.record(eventId, second.code(), "browser").boothId()).isEqualTo(car.getId());
        assertThat(report().traffic().paths()).containsExactly(
                new QrBoothTrafficService.Path(List.of(robot.getId(), car.getId()), 1, false));
    }

    @Test
    void unlinkingBoothPreventsReuseAndPreservesHistory() {
        var code = service.issue(event.getId(), robot.getId()).getFirst();
        qr.record(event.getId(), code.code(), "browser");
        event.removeBooth(robot);
        assertInactiveWithHistory(code);
    }

    @Test
    void hidingAnEventDisablesAllPrintedCodesAndExistingVisitTokens() {
        var id = event.getId();
        String location = qr.create(id, "Gate").code();
        String onsite = service.issue(id, robot.getId()).getFirst().code();
        String booklet = service.issueBooklet(id, List.of(robot.getId())).getFirst().code();
        var visit = qr.record(id, onsite, "reader");
        event.setIsPublic(false);
        em.flush();
        em.clear();

        for (String code : List.of(location, onsite, booklet)) {
            assertThatThrownBy(() -> qr.record(id, code, "reader")).isInstanceOf(ApiException.class);
        }
        assertThatThrownBy(() -> qr.recordAction(id, visit.token(), "reader", robot.getId(), QrActionType.BOOTH_VIEW))
                .isInstanceOf(ApiException.class);
        assertThat(visits.count()).isOne();
        assertThat(report().traffic().uniqueVisitors()).isOne();
    }

    @Test
    void softDeletingBoothPreventsReuseAndPreservesHistory() {
        var code = service.issue(event.getId(), robot.getId()).getFirst();
        var visit = qr.record(event.getId(), code.code(), "browser");
        robot.markAsDeleted();
        assertInactiveWithHistory(code);
        assertThatThrownBy(() -> qr.recordAction(event.getId(), visit.token(), "browser",
                robot.getId(), QrActionType.BOOTH_VIEW)).isInstanceOf(ApiException.class);
    }

    private void assertInactiveWithHistory(QrBoothService.Code code) {
        em.flush();
        em.clear();
        assertThat(service.issue(event.getId(), null)).extracting(QrBoothService.Code::boothId)
                .containsExactly(car.getId());
        assertThatThrownBy(() -> service.issue(event.getId(), robot.getId()))
                .isInstanceOf(ApiException.class).extracting("errorCode").isEqualTo(ErrorCode.BOOTH_NOT_FOUND);
        assertThatThrownBy(() -> qr.record(event.getId(), code.code(), "another"))
                .isInstanceOf(ApiException.class).extracting("errorCode").isEqualTo(ErrorCode.BOOTH_NOT_FOUND);
        assertThat(visits.count()).isOne();
        var report = report();
        assertThat(report.booths()).extracting(QrBoothService.Booth::boothId).containsExactly(car.getId());
        assertThat(report.traffic().booths()).contains(new QrBoothTrafficService.Stop(robot.getId(), 1, 1, 1, 1));
    }
}
