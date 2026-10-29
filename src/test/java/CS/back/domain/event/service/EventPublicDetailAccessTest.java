package CS.back.domain.event.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import CS.back.domain.booth.dto.BoothPublicListItemDto;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.service.BoothCooldownViewSyncService;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleId;
import CS.back.domain.event.entity.EventRoleType;
import CS.back.domain.event.entity.Status;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.global.S3.S3UploadUtil;
import CS.back.global.S3.service.S3AsyncService;
import CS.back.global.exception.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class EventPublicDetailAccessTest {
    private final EventRepository eventRepository = mock(EventRepository.class);
    private final EventRoleRepository eventRoleRepository = mock(EventRoleRepository.class);
    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final BoothRepository boothRepository = mock(BoothRepository.class);
    private final EventBoothSlotAssignmentRepository boothSlotAssignmentRepository = mock(EventBoothSlotAssignmentRepository.class);
    private final MapLayoutRepository mapLayoutRepository = mock(MapLayoutRepository.class);
    private final BoothCooldownViewSyncService boothCooldownViewSyncService = mock(BoothCooldownViewSyncService.class);
    private final EventCooldownViewSyncService eventCooldownViewSyncService = mock(EventCooldownViewSyncService.class);
    private EventServiceImpl service;

    @BeforeEach
    void setUp() throws Exception {
        S3AsyncService s3AsyncService = mock(S3AsyncService.class);
        service = constructService(s3AsyncService);
        when(boothRepository.findBoothIdsByEventId(anyLong())).thenReturn(List.of());
        when(boothSlotAssignmentRepository.findLinkedBoothIdsByEvent_Id(anyLong())).thenReturn(List.of());
        when(mapLayoutRepository.findByEventId(anyLong())).thenReturn(Optional.empty());
    }

    private EventServiceImpl constructService(S3AsyncService s3AsyncService) throws Exception {
        Constructor<?> constructor = Arrays.stream(EventServiceImpl.class.getConstructors())
                .findFirst()
                .orElseThrow();
        Object[] arguments = Arrays.stream(constructor.getParameterTypes())
                .map(type -> dependencyFor(type, s3AsyncService))
                .toArray();
        return (EventServiceImpl) constructor.newInstance(arguments);
    }

    private Object dependencyFor(Class<?> type, S3AsyncService s3AsyncService) {
        if (type == EventRepository.class) return eventRepository;
        if (type == EventRoleRepository.class) return eventRoleRepository;
        if (type == MemberRepository.class) return memberRepository;
        if (type == BoothRepository.class) return boothRepository;
        if (type == EventBoothSlotAssignmentRepository.class) return boothSlotAssignmentRepository;
        if (type == MapLayoutRepository.class) return mapLayoutRepository;
        if (type == BoothCooldownViewSyncService.class) return boothCooldownViewSyncService;
        if (type == EventCooldownViewSyncService.class) return eventCooldownViewSyncService;
        if (type == S3AsyncService.class) return s3AsyncService;
        if (type == S3UploadUtil.class) return new S3UploadUtil(s3AsyncService);
        if (type == ObjectMapper.class) return new ObjectMapper().findAndRegisterModules();
        if (type == EventCascadeDeleteService.class) return mock(EventCascadeDeleteService.class);
        if (type == ReactFlowMapLayoutPatcher.class) return mock(ReactFlowMapLayoutPatcher.class);
        return mock(type);
    }

    @Test
    void anonymousPublicEventDetailReturnsItsDto() {
        when(eventRepository.findByIdWithRoles(10L)).thenReturn(Optional.of(event(10L, true)));
        EventResponseDto response = service.getEvent(10L, null);
        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getTitle()).isEqualTo("Public QA Event");
    }

    @Test
    void anonymousPrivateEventDetailIsIndistinguishableFromMissingEvent() {
        when(eventRepository.findByIdWithRoles(11L)).thenReturn(Optional.of(event(11L, false)));
        assertThatThrownBy(() -> service.getEvent(11L, null)).isInstanceOf(ApiException.class).hasMessageContaining("존재하지 않는 이벤트입니다.");
        verifyNoInteractions(memberRepository, eventRoleRepository);
    }

    @Test
    void organizerCanStillReadItsPrivateEventThroughTheRoleAwareDetailPath() {
        Event privateEvent = event(15L, false);
        Member organizer = mock(Member.class);
        EventRole organizerRole = mock(EventRole.class);
        when(eventRepository.findByIdWithRoles(15L)).thenReturn(Optional.of(privateEvent));
        when(memberRepository.findById(101L)).thenReturn(Optional.of(organizer));
        when(organizer.getRole()).thenReturn(Role.USER);
        when(eventRoleRepository.findById(new EventRoleId(101L, 15L))).thenReturn(Optional.of(organizerRole));
        when(organizerRole.getRole()).thenReturn(EventRoleType.ORGANIZER);

        EventResponseDto response = service.getEvent(15L, 101L);

        assertThat(response.getId()).isEqualTo(15L);
        verify(eventRoleRepository).findById(new EventRoleId(101L, 15L));
    }

    @Test
    void managementListKeepsPrivateEventsForTheAuthenticatedRoleHolder() {
        Event privateEvent = event(16L, false);
        when(memberRepository.existsById(101L)).thenReturn(true);
        when(eventRepository.findAllWithRolesByMemberIdAndRoleIn(
                101L, List.of("BOOTH_OWNER", "ORGANIZER", "STAFF")))
                .thenReturn(List.of(privateEvent));

        List<EventResponseDto> events = service.getEventsByMemberId(101L);

        assertThat(events).extracting(EventResponseDto::getId).containsExactly(16L);
    }

    @Test
    void missingEventDetailFailsWithoutLoadingBoothRelations() {
        when(eventRepository.findByIdWithRoles(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getEvent(404L, null)).isInstanceOf(ApiException.class).hasMessageContaining("존재하지 않는 이벤트입니다.");
        verifyNoInteractions(boothRepository, boothSlotAssignmentRepository, mapLayoutRepository);
    }

    @Test
    void publicEventWithoutBoothsReturnsAnEmptyPublicList() {
        when(eventRepository.findById(12L)).thenReturn(Optional.of(event(12L, true)));
        assertThat(service.getBoothsByEventId(12L)).isEmpty();
        verify(boothRepository).findBoothIdsByEventId(12L);
    }

    @Test
    void publicEventReturnsOnlyItsLinkedBoothListItems() {
        when(eventRepository.findById(13L)).thenReturn(Optional.of(event(13L, true)));
        when(boothRepository.findBoothIdsByEventId(13L)).thenReturn(List.of(81L));
        BoothPublicListItemDto booth = new BoothPublicListItemDto();
        booth.setId(81L); booth.setName("QA booth"); booth.setTitle("Public booth"); booth.setDescription("A public description");
        when(boothRepository.findPublicListDtosByBoothIds(List.of(81L))).thenReturn(List.of(booth));
        List<BoothPublicListItemDto> result = service.getBoothsByEventId(13L);
        assertThat(result).singleElement().satisfies(item -> {
            assertThat(item.getId()).isEqualTo(81L);
            assertThat(item.getSearchText()).contains("QA booth").contains("Public booth");
        });
        ArgumentCaptor<List<Long>> ids = ArgumentCaptor.forClass(List.class);
        verify(boothRepository).findPublicListDtosByBoothIds(ids.capture());
        assertThat(ids.getValue()).containsExactly(81L);
    }

    @Test
    void anonymousPrivateEventCannotExposeItsLinkedBooths() {
        when(eventRepository.findById(14L)).thenReturn(Optional.of(event(14L, false)));
        when(boothRepository.findBoothIdsByEventId(14L)).thenReturn(List.of(91L));
        assertThatThrownBy(() -> service.getBoothsByEventId(14L)).isInstanceOf(ApiException.class).hasMessageContaining("존재하지 않는 이벤트입니다.");
        org.mockito.Mockito.verify(boothRepository, org.mockito.Mockito.never()).findPublicListDtosByBoothIds(org.mockito.ArgumentMatchers.anyList());
    }

    private static Event event(Long id, boolean isPublic) {
        Event event = Event.builder().title("Public QA Event").description("description")
                .startDate(LocalDateTime.of(2030, 1, 1, 10, 0)).endDate(LocalDateTime.of(2030, 1, 1, 18, 0))
                .location("QA").status(Status.UPCOMING).isPublic(isPublic).build();
        ReflectionTestUtils.setField(event, "id", id);
        return event;
    }
}
