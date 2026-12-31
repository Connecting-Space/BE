package CS.back.domain.qr;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.boothRating.BoothRatingController;
import CS.back.domain.boothRating.BoothRatingService;
import CS.back.domain.boothRating.RatingRequest;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.Status;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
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
import org.springframework.context.annotation.Import;

@DataJpaTest(showSql = false, properties = {"spring.test.database.replace=ANY", "spring.jpa.hibernate.ddl-auto=create-drop", "spring.sql.init.mode=never"})
@Import({QrService.class, EventBoothLinks.class, ReactFlowMapLayoutPatcher.class, ObjectMapper.class,
        VisitorIdService.class, BoothRatingService.class, BoothRatingController.class})
class QrFeedbackTest {
    @Autowired BoothRatingController controller;
    @Autowired VisitorIdService visitors;
    @Autowired QrService qr;
    @Autowired QrActionRepository actions;
    @Autowired QrVisitRepository visits;
    @Autowired BoothRatingService ratings;
    @Autowired EventRepository events;
    @Autowired MemberRepository members;
    @Autowired BoothRepository booths;
    @Autowired EntityManager em;
    Long eventId, boothId, memberId;
    String code;

    private Long member(String name) {
        return members.save(Member.builder().name(name).email(name + "@example.org").role(Role.USER).build()).getId();
    }

    @BeforeEach
    void setup() {
        memberId = member("visitor");
        var booth = new Booth();
        booth.setOwner(members.getReferenceById(member("owner")));
        booth.setTitle("Robot");
        booth.setName("Robot");
        booth.setDescription("demo");
        boothId = booths.save(booth).getId();
        Event event = Event.builder().title("Expo").description("demo").location("Seoul")
                .startDate(LocalDateTime.now()).endDate(LocalDateTime.now().plusDays(1))
                .status(Status.ONGOING).build();
        event.getBooths().add(booth);
        eventId = events.saveAndFlush(event).getId();
        code = qr.create(eventId, "Gate").code();
    }

    private String view(String placement, String browser) {
        String token = qr.record(eventId, placement, browser).token();
        qr.recordAction(eventId, token, browser, boothId, QrActionType.BOOTH_VIEW);
        return token;
    }

    private String cookie(String browser) {
        return browser + ":" + visitors.sign(browser);
    }

    private QrService.Row report(String placement) {
        em.flush();
        em.clear();
        var today = AnalyticsDateTimeSupport.todayKst();
        return qr.report(eventId, today, today).stream().filter(r -> r.code().equals(placement)).findFirst().orElseThrow();
    }

    @Test
    void eachQrUsesOnlyItsOwnRatingsWhileTheBoothIncludesDirectVisits() {
        String second = qr.create(eventId, "Side gate").code();
        var firstView = view(code, "browser1");
        var secondView = view(second, "browser2");
        controller.create(memberId, boothId, new RatingRequest(eventId, 5, "Great", firstView), cookie("browser1"));
        controller.create(member("second"), boothId, new RatingRequest(eventId, 1, null, secondView), cookie("browser2"));
        controller.create(member("direct"), boothId, new RatingRequest(eventId, 3, null, null), null);

        assertThat(report(code).booths().getFirst().actions()).contains(
                new QrService.Metric(QrActionType.RATING, 1, 1, 5.0));
        assertThat(report(second).booths().getFirst().actions()).contains(
                new QrService.Metric(QrActionType.RATING, 1, 1, 1.0));
        assertThat(ratings.list(boothId)).hasSize(3);
    }

    @Test
    void onlyVerifiedReadersCountForBookletEngagement() {
        var booklet = new QrPlacement(events.findById(eventId).orElseThrow(), "책자", boothId, QrSource.BOOKLET);
        em.persist(booklet);
        String token = view(booklet.getCode(), "reader");
        controller.create(memberId, boothId, new RatingRequest(eventId, 4, "demo", token), cookie("reader"));
        controller.create(member("other"), boothId, new RatingRequest(eventId, 1, null, token), cookie("other"));
        controller.create(member("unsigned"), boothId, new RatingRequest(eventId, 2, null, token), "reader:invalid");
        String noView = qr.record(eventId, code, "other").token();
        controller.create(member("unviewed"), boothId, new RatingRequest(eventId, 3, null, noView), cookie("other"));

        assertThat(report(booklet.getCode()).booths().getFirst().actions()).contains(
                new QrService.Metric(QrActionType.RATING, 1, 1, 4.0));
        assertThat(report(code).engagedVisitors()).isZero();
        assertThat(ratings.list(boothId)).hasSize(4);
    }

    @Test
    void noDirectTrackingOrLegacyUiRowsForFeedback() {
        String token = view(code, "browser");
        var visit = visits.findAll().getFirst();
        for (var type : List.of(QrActionType.BOOTH_LIKE, QrActionType.COMMENT, QrActionType.RATING)) {
            actions.save(new QrAction(visit, boothId, type, LocalDateTime.now()));
            assertThatThrownBy(() -> qr.recordAction(eventId, token, "browser", boothId, type))
                    .isInstanceOf(ApiException.class);
        }
        assertThat(report(code).engagedVisitors()).isZero();
    }

    @Test
    void privateAndDeletedEventsDoNotExposeOrAcceptVisitorRatings() {
        var input = new RatingRequest(eventId, 5, "This review must follow event visibility", null);
        ratings.create(memberId, boothId, input);
        var event = events.findById(eventId).orElseThrow();
        assertThat(ratings.list(boothId)).hasSize(1);
        event.setIsPublic(false);
        assertThat(ratings.list(boothId)).isEmpty();
        assertThatThrownBy(() -> ratings.create(member("private"), boothId, input)).isInstanceOf(ApiException.class);
        event.setIsPublic(true);
        event.markAsDeleted();
        assertThat(ratings.list(boothId)).isEmpty();
        assertThatThrownBy(() -> ratings.create(member("deleted"), boothId, input)).isInstanceOf(ApiException.class);
    }

    @Test
    void validationAndDuplicateRatingsCannotInflateTheReport() {
        var token = view(code, "browser");
        assertThatThrownBy(() -> ratings.create(null, boothId, new RatingRequest(eventId, 3, "", null)))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ratings.create(memberId, boothId, new RatingRequest(eventId, 6, "", null)))
                .isInstanceOf(ApiException.class);
        var input = new RatingRequest(eventId, 4, null, token);
        controller.create(memberId, boothId, input, cookie("browser"));
        assertThatThrownBy(() -> controller.create(memberId, boothId, input, cookie("browser")))
                .isInstanceOf(ApiException.class);
        assertThat(report(code).booths().getFirst().actions()).containsExactlyInAnyOrder(
                new QrService.Metric(QrActionType.BOOTH_VIEW, 1, 1, null),
                new QrService.Metric(QrActionType.RATING, 1, 1, 4.0));
    }

    @Test
    void analyticsFailureDoesNotChangeTheRatingResponseOrStorage() {
        var unavailable = mock(QrService.class);
        var isolated = new BoothRatingController(ratings, unavailable);
        String token = view(code, "viewer");
        String cookie = cookie("viewer");
        doThrow(new IllegalStateException("Analytics unavailable")).when(unavailable)
                .recordRating(eq(eventId), eq(boothId), anyLong(), eq(token), eq(cookie));
        var result = isolated.create(memberId, boothId, new RatingRequest(eventId, 4, null, token), cookie);
        assertThat(result.getStatusCode().value()).isEqualTo(201);
        verify(unavailable).recordRating(eq(eventId), eq(boothId), anyLong(), eq(token), eq(cookie));
        assertThat(report(code).engagedVisitors()).isZero();
        assertThat(ratings.list(boothId)).hasSize(1);
    }

    @Test
    void aBoothCannotBeRatedUnderAnUnrelatedEventOrAfterBeingRemoved() {
        var unrelated = events.saveAndFlush(Event.builder().title("Other").description("demo").location("Seoul")
                .startDate(LocalDateTime.now()).endDate(LocalDateTime.now().plusDays(1))
                .status(Status.ONGOING).build());
        var foreign = new RatingRequest(unrelated.getId(), 5, "not linked", null);
        assertThatThrownBy(() -> ratings.create(memberId, boothId, foreign)).isInstanceOf(ApiException.class);
        assertThat(ratings.list(boothId)).isEmpty();
        booths.findById(boothId).orElseThrow().markAsDeleted();
        var local = new RatingRequest(eventId, 5, "removed", null);
        assertThatThrownBy(() -> ratings.create(memberId, boothId, local)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ratings.list(boothId)).isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsFractionalRatingsAndAcceptsOptionalQrContext() throws Exception {
        var mapper = new ObjectMapper();
        assertThatThrownBy(() -> mapper.readValue("{\"eventId\":7,\"score\":3.5}", RatingRequest.class))
                .isInstanceOf(com.fasterxml.jackson.core.JsonProcessingException.class);
        assertThat(mapper.readValue("{\"eventId\":7,\"score\":3}", RatingRequest.class))
                .isEqualTo(new RatingRequest(7L, 3, null, null));
        assertThat(mapper.readValue("{\"eventId\":7,\"score\":5,\"visitToken\":\"example\"}", RatingRequest.class))
                .isEqualTo(new RatingRequest(7L, 5, null, "example"));
    }
}
