package CS.back.domain.event.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.service.BoothCooldownViewSyncService;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventRoleType;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.domain.member.entity.Gender;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.repository.MemberRepository;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import CS.back.global.S3.S3UploadUtil;
import CS.back.global.S3.service.S3AsyncService;
import CS.back.global.qa.MutationEventOwnershipService;
import CS.back.global.qa.MutationEventRunContext;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

class EventCreateOrganizerAssignmentTest {

    private final EventRepository eventRepository = mock(EventRepository.class);
    private final EventRoleRepository eventRoleRepository = mock(EventRoleRepository.class);
    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final S3AsyncService s3AsyncService = mock(S3AsyncService.class);
    private final MutationEventOwnershipService mutationEventOwnershipService = mock(MutationEventOwnershipService.class);
    private final BoothRepository boothRepository = mock(BoothRepository.class);
    private final EventBoothSlotAssignmentRepository boothSlotAssignmentRepository = mock(EventBoothSlotAssignmentRepository.class);
    private final MapLayoutRepository mapLayoutRepository = mock(MapLayoutRepository.class);
    private EventServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new EventServiceImpl(
                eventRepository,
                eventRoleRepository,
                mock(EventCascadeDeleteService.class),
                memberRepository,
                boothRepository,
                boothSlotAssignmentRepository,
                mapLayoutRepository,
                mock(ReactFlowMapLayoutPatcher.class),
                new S3UploadUtil(s3AsyncService),
                objectMapper(),
                s3AsyncService,
                mock(BoothCooldownViewSyncService.class),
                mock(EventCooldownViewSyncService.class),
                mutationEventOwnershipService);
        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(boothRepository.findBoothIdsByEventId(any())).thenReturn(List.of());
        when(boothSlotAssignmentRepository.findLinkedBoothIdsByEvent_Id(any())).thenReturn(List.of());
        when(mapLayoutRepository.findByEventId(any())).thenReturn(Optional.empty());
    }

    @Test
    void createAssignsOrganizerOnlyToTheCreatingMember() throws Exception {
        when(memberRepository.findById(1L)).thenReturn(Optional.of(member(1L, Role.USER)));

        service.createEvent(1L, "{\"title\":\"QA Event\",\"role\":\"ADMIN\"}", List.of()).join();

        ArgumentCaptor<Event> saved = ArgumentCaptor.forClass(Event.class);
        verify(eventRepository).save(saved.capture());
        verify(s3AsyncService, never()).uploadFile(any(), any(), any());
        verify(eventRoleRepository, never()).save(any());
        assertThat(saved.getValue().getEventRoles()).singleElement().satisfies(role -> {
            assertThat(role.getRole()).isEqualTo(EventRoleType.ORGANIZER);
            assertThat(role.getMember().getId()).isEqualTo(1L);
            assertThat(role.getMember().getRole()).isEqualTo(Role.USER);
        });
    }

    @Test
    void nullImagesAlsoCreateOrganizerWithoutAnyS3Call() throws Exception {
        when(memberRepository.findById(1L)).thenReturn(Optional.of(member(1L, Role.USER)));

        service.createEvent(1L, validEventData(), null).join();

        ArgumentCaptor<Event> saved = ArgumentCaptor.forClass(Event.class);
        verify(eventRepository).save(saved.capture());
        assertThat(saved.getValue().getImageUrls()).isEmpty();
        assertThat(saved.getValue().getEventRoles()).singleElement().satisfies(role -> {
            assertThat(role.getRole()).isEqualTo(EventRoleType.ORGANIZER);
            assertThat(role.getMember().getId()).isEqualTo(1L);
        });
        verify(s3AsyncService, never()).uploadFile(any(), any(), any());
    }

    @Test
    void approvedMutationRunFlushesEventAndRoleBeforeRecordingOwnership() throws Exception {
        when(memberRepository.findById(1L)).thenReturn(Optional.of(member(1L, Role.USER)));
        MutationEventRunContext context = org.mockito.Mockito.mock(MutationEventRunContext.class);
        when(mutationEventOwnershipService.requireApprovedImagelessEventRun(1L, List.of())).thenReturn(context);

        service.createEvent(1L, validEventData(), List.of()).join();

        ArgumentCaptor<Event> saved = ArgumentCaptor.forClass(Event.class);
        verify(eventRepository).save(saved.capture());
        verify(eventRepository).flush();
        verify(mutationEventOwnershipService).recordCreatedEventAndOrganizer(context, saved.getValue(), saved.getValue().getEventRoles().get(0));
        verify(s3AsyncService, never()).uploadFile(any(), any(), any());
    }

    @Test
    void ownershipInsertFailureEscapesTheTransactionalMethodBeforeItCanReportCreation() throws Exception {
        when(memberRepository.findById(1L)).thenReturn(Optional.of(member(1L, Role.USER)));
        MutationEventRunContext context = org.mockito.Mockito.mock(MutationEventRunContext.class);
        when(mutationEventOwnershipService.requireApprovedImagelessEventRun(1L, List.of())).thenReturn(context);
        org.mockito.Mockito.doThrow(new IllegalStateException("ownership constraint failed"))
                .when(mutationEventOwnershipService).recordCreatedEventAndOrganizer(eq(context), any(Event.class), any());

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class, () -> service.createEvent(1L, validEventData(), List.of()));

        verify(eventRepository).flush();
        verify(mutationEventOwnershipService).recordCreatedEventAndOrganizer(eq(context), any(Event.class), any());
    }

    @Test
    void missingMemberFailsBeforeUpload() {
        when(memberRepository.findById(1L)).thenReturn(Optional.empty());

        org.junit.jupiter.api.Assertions.assertThrows(
                CS.back.global.exception.ApiException.class,
                () -> service.createEvent(1L, "{\"title\":\"QA Event\"}", List.of()));

        verifyNoInteractions(s3AsyncService, eventRepository, eventRoleRepository);
    }

    private static ObjectMapper objectMapper() {
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return objectMapper;
    }

    private static String validEventData() {
        return "{\"title\":\"QA Event\",\"description\":\"No image\",\"startDate\":\"2099-01-01T10:00:00\",\"endDate\":\"2099-01-01T12:00:00\",\"location\":\"QA\",\"categories\":[],\"awardTeams\":[]}";
    }

    private static Member member(Long id, Role role) {
        Member member = Member.createMember(
                "member-" + id + "@example.invalid",
                "encoded",
                "Member " + id,
                "qa",
                Gender.OTHER,
                "2000-01-01",
                null);
        ReflectionTestUtils.setField(member, "id", id);
        ReflectionTestUtils.setField(member, "role", role);
        return member;
    }
}
