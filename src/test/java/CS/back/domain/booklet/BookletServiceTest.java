package CS.back.domain.booklet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import CS.back.domain.booth.entity.Booth;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventBoothSlotAssignment;
import CS.back.domain.event.entity.Status;
import CS.back.domain.qr.EventBoothLinks;
import CS.back.domain.map.entity.MapLayout;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.global.auth.AuthHelper;
import CS.back.global.auth.EventRoleHelper;
import CS.back.global.exception.ApiException;
import CS.back.global.exception.GlobalExceptionHandler;
import CS.back.global.response.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DataJpaTest(showSql = false, properties = {"spring.test.database.replace=ANY", "spring.jpa.hibernate.ddl-auto=create-drop", "spring.sql.init.mode=never"})
@Import({BookletService.class, BookletController.class, EventBoothLinks.class,
        ReactFlowMapLayoutPatcher.class, ObjectMapper.class, BookletServiceTest.MethodSecurity.class})
class BookletServiceTest {
    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurity {}

    @Autowired EntityManager em;
    @Autowired BookletService service;
    @Autowired BookletController controller;
    @MockitoBean(name = "auth") AuthHelper auth;
    @MockitoBean(name = "eventRoleAuth") EventRoleHelper roles;
    private Event event;
    private Member owner;
    private Booth work;
    private static final String ENDPOINT = "/api/dashboard/events/{id}/booklet";
    private static final long ORGANIZER = 42L;

    private Event event(int offsetDays) {
        var start = LocalDateTime.now().plusDays(offsetDays);
        var e = Event.builder().title("부스터 전시").description("소개").location("서울")
                .startDate(start).endDate(start.plusDays(1)).status(Status.UPCOMING).build();
        em.persist(e);
        return e;
    }

    private Booth booth(String title) {
        var b = new Booth();
        b.setTitle(title);
        b.setName("팀 " + title);
        b.setOwner(owner);
        b.setDescription("원문\n" + "상세 설명 ".repeat(500));
        b.setTeamNumber("A-12");
        b.setCategory("기계");
        b.setAwardTeam("우수상");
        b.setTitleImage("https://example.org/booth.jpg");
        em.persist(b);
        return b;
    }

    @BeforeEach
    void setup() {
        owner = Member.builder().role(Role.USER).name("private name").email("private@example.org").build();
        em.persist(owner);
        event = event(-2);
        work = booth("로봇");
        event.addBooth(work);
        em.flush();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(ORGANIZER, null, List.of()));
        when(roles.hasOrganizerRole(ORGANIZER, event.getId())).thenReturn(true);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    private MockMvc mvc() {
        var mapper = new ObjectMapper().findAndRegisterModules().disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver()).build();
    }

    private BookletDraft.Entry entry(Long boothId) {
        return new BookletDraft.Entry(boothId, "A", "팀명", "01", "편집한 작품", "참여자",
                "지도교수", "편집 요약", "수상", true);
    }

    @Test
    void returnsCompleteOriginalTextOnceForEachActiveDirectSlotAndMapBooth() throws Exception {
        var slotOnly = booth("슬롯");
        var mapOnly = booth("배치도");
        var removed = booth("삭제됨");
        event.addBooth(removed);
        removed.markAsDeleted();
        booth("미연결");
        var slot = new EventBoothSlotAssignment();
        slot.setMember(owner);
        slot.setEvent(event);
        slot.setLinkedBooth(slotOnly);
        slot.setSlotId("slot-1");
        em.persist(slot);
        em.persist(MapLayout.builder().event(event).mapJson("""
                {"booths":[{"linkedBoothId":"%d"},{"linkedBoothId":"%d"}]}
                """.formatted(mapOnly.getId(), work.getId())).build());
        em.flush();
        em.clear();
        var detail = service.get(event.getId());
        assertThat(detail.status()).isEqualTo(Status.COMPLETED);
        assertThat(detail.booths()).extracting(BookletService.Work::boothId)
                .containsExactly(work.getId(), slotOnly.getId(), mapOnly.getId());
        assertThat(detail.booths().getFirst()).isEqualTo(new BookletService.Work(work.getId(), work.getTitle(),
                work.getName(), "A-12", "기계", work.getDescription(), "우수상", work.getTitleImage()));
        var response = mvc().perform(get(ENDPOINT, event.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.draft").hasJsonPath())
                .andExpect(jsonPath("$.data.draft").doesNotExist())
                .andExpect(jsonPath("$.data.startDate").isString())
                .andExpect(jsonPath("$.data.booths[0].description").value(work.getDescription()))
                .andReturn().getResponse().getContentAsString();
        assertThat(response).doesNotContain("ownerId", "ownerName", "private@example.org", "likesCount",
                "viewCount", "qr", "visitorKey");
        var draft = new BookletDraft("표지", null, List.of(entry(mapOnly.getId()), entry(slotOnly.getId())));
        service.save(event.getId(), draft);
        em.flush();
        em.clear();
        assertThat(service.get(event.getId()).draft()).isEqualTo(draft);
    }

    @Test
    void savesEmptyOverridesAndFalseThroughHttpAndReplacesTheDraftWithoutEditingSources() throws Exception {
        var mvc = mvc();
        var json = """
                {"title":"","intro":null,"entries":[{"boothId":%d,"team":null,"summary":"","hidden":false}]}
                """.formatted(work.getId());
        mvc.perform(post(ENDPOINT, event.getId()).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value(""))
                .andExpect(jsonPath("$.data.entries[0].hidden").value(false));
        em.flush();
        em.clear();
        mvc.perform(get(ENDPOINT, event.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.draft.title").value(""))
                .andExpect(jsonPath("$.data.draft.intro").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.draft.entries[0].summary").value(""))
                .andExpect(jsonPath("$.data.draft.entries[0].team").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.draft.entries[0].title").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.draft.entries[0].hidden").value(false));
        var replacement = new BookletDraft(null, "새 인사말", List.of());
        service.save(event.getId(), replacement);
        em.flush();
        em.clear();
        assertThat(service.get(event.getId()).draft()).isEqualTo(replacement);
        assertThat(em.createQuery("select count(b) from EventBooklet b", Long.class).getSingleResult()).isOne();
        assertThat(em.find(Booth.class, work.getId()).getDescription()).isEqualTo(work.getDescription());
        assertThat(em.find(Event.class, event.getId()).getTitle()).isEqualTo(event.getTitle());
    }

    @Test
    void separatesAnUpcomingEventUsingTheSameBoothAndHidesUnlinkedOverrides() {
        var next = event(5);
        next.addBooth(work);
        var draft = new BookletDraft("기존 행사", null, List.of(entry(work.getId())));
        service.save(event.getId(), draft);
        assertThat(service.get(next.getId()).draft()).isNull();
        assertThat(service.get(next.getId()).status()).isEqualTo(Status.UPCOMING);
        var preview = new BookletDraft("새 행사", null, List.of(entry(work.getId())));
        service.save(next.getId(), preview);
        event.removeBooth(work);
        em.flush();
        em.clear();
        assertThat(service.get(next.getId()).draft()).isEqualTo(preview);
        assertThat(service.get(event.getId()).draft()).isEqualTo(new BookletDraft("기존 행사", null, List.of()));
        assertThat(service.get(event.getId()).booths()).isEmpty();
    }

    @Test
    void rejectsDuplicateDeletedOrForeignEntriesAndRetainsLastValidDraft() {
        var foreign = booth("다른 행사");
        event(3).addBooth(foreign);
        var removed = booth("삭제");
        event.addBooth(removed);
        removed.markAsDeleted();
        var draft = new BookletDraft("표지", null, List.of(entry(work.getId())));
        service.save(event.getId(), draft);
        em.flush();
        em.clear();
        for (var id : List.of(work.getId(), foreign.getId(), removed.getId())) {
            var invalid = new BookletDraft(null, null, List.of(entry(work.getId()), entry(id)));
            assertThatThrownBy(() -> service.save(event.getId(), invalid)).isInstanceOf(ApiException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.BAD_REQUEST);
        }
        assertThat(service.get(event.getId()).draft()).isEqualTo(draft);
    }

    @Test
    void rejectsMalformedAndOversizedFieldsBeforeSaving() throws Exception {
        var mvc = mvc();
        for (String json : List.of("{}", "{\"entries\":[null]}", "{\"entries\":[{\"boothId\":1.7}]}",
                "{\"title\":42,\"entries\":[]}", "{\"intro\":false,\"entries\":[]}",
                "{\"title\":\"" + "X".repeat(256) + "\",\"entries\":[]}",
                "{\"entries\":[{\"boothId\":" + work.getId() + ",\"hidden\":1}]}",
                "{\"entries\":[{\"boothId\":" + work.getId() + ",\"summary\":\"" + "X".repeat(20_001) + "\"}]}")) {
            mvc.perform(post(ENDPOINT, event.getId()).contentType(MediaType.APPLICATION_JSON).content(json))
                    .andExpect(status().isBadRequest());
        }
        assertThat(service.get(event.getId()).draft()).isNull();
    }

    @Test
    void checksOrganizerPrivilegesForTheRequestedEventOnBothMethodsAndAllowsAdmins() {
        var next = event(5);
        var draft = new BookletDraft(null, null, List.of());
        assertThatThrownBy(() -> controller.get(ORGANIZER, next.getId())).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.save(ORGANIZER, next.getId(), draft)).isInstanceOf(AccessDeniedException.class);
        when(auth.isAdmin(ORGANIZER)).thenReturn(true);
        assertThat(controller.save(ORGANIZER, next.getId(), draft).getData()).isEqualTo(draft);
        assertThat(controller.get(ORGANIZER, next.getId()).getData().draft()).isEqualTo(draft);
        next.markAsDeleted();
        assertThatThrownBy(() -> service.get(next.getId())).isInstanceOf(ApiException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.EVENT_NOT_FOUND);
        assertThatThrownBy(() -> service.save(next.getId(), draft)).isInstanceOf(ApiException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.EVENT_NOT_FOUND);
    }
}
