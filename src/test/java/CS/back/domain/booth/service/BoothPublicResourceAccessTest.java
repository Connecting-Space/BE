package CS.back.domain.booth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import CS.back.domain.board.service.BoardService;
import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothOwnerMemberRepository;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.boothLike.repository.BoothLikeRepository;
import CS.back.domain.comment.repository.CommentRepository;
import CS.back.domain.consent.service.ContentConsentHistoryService;
import CS.back.domain.evaluation.repository.EvaluationAssignmentRepository;
import CS.back.domain.evaluation.repository.EvaluationRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.Status;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.service.EventRoleService;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.S3.S3UploadUtil;
import CS.back.global.S3.service.S3AsyncService;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class BoothPublicResourceAccessTest {

    private final BoothRepository boothRepository = mock(BoothRepository.class);
    private final BoothOwnerMemberRepository boothOwnerMemberRepository = mock(BoothOwnerMemberRepository.class);
    private final EventRepository eventRepository = mock(EventRepository.class);
    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final EventRoleService eventRoleService = mock(EventRoleService.class);
    private BoothServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new BoothServiceImpl(
                boothRepository,
                boothOwnerMemberRepository,
                eventRepository,
                memberRepository,
                eventRoleService,
                mock(BoardService.class),
                mock(EvaluationRepository.class),
                mock(EvaluationAssignmentRepository.class),
                mock(CommentRepository.class),
                mock(BoothLikeRepository.class),
                mock(EventBoothSlotAssignmentRepository.class),
                mock(MapLayoutRepository.class),
                mock(ReactFlowMapLayoutPatcher.class),
                mock(S3UploadUtil.class),
                new ObjectMapper(),
                mock(S3AsyncService.class),
                mock(ContentConsentHistoryService.class),
                mock(BoothCooldownViewSyncService.class));
    }

    @Test
    void anonymousCannotReadBoothLinkedOnlyToPrivateEventsById() {
        Booth booth = booth(71L, 11L, privateEvent(14L));
        when(boothRepository.findByIdWithOwner(71L)).thenReturn(Optional.of(booth));

        assertThatThrownBy(() -> service.getBooth(null, 71L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("존재하지 않는 부스입니다.");
    }

    @Test
    void publicLinkedBoothRemainsReadableByAnonymousUser() {
        Booth booth = booth(72L, 11L, publicEvent(15L));
        when(boothRepository.findByIdWithOwner(72L)).thenReturn(Optional.of(booth));

        BoothResponseDto dto = service.getBooth(null, 72L);

        assertThat(dto.getId()).isEqualTo(72L);
        assertThat(dto.getTitle()).isEqualTo("QA booth");
        assertThat(dto.getOwnerId()).isNull();
    }

    @Test
    void boothOwnerCanStillReadItsPrivateLinkedBooth() {
        Booth booth = booth(73L, 101L, privateEvent(16L));
        when(boothRepository.findByIdWithOwner(73L)).thenReturn(Optional.of(booth));

        assertThat(service.getBooth(101L, 73L).getId()).isEqualTo(73L);
    }

    @Test
    void authenticatedUserWithoutPrivateEventRoleCannotReadItsBooth() {
        Booth booth = booth(75L, 102L, privateEvent(18L));
        Member user = mock(Member.class);
        when(boothRepository.findByIdWithOwner(75L)).thenReturn(Optional.of(booth));
        when(memberRepository.findById(202L)).thenReturn(Optional.of(user));
        when(user.getRole()).thenReturn(Role.USER);

        assertThatThrownBy(() -> service.getBooth(202L, 75L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("존재하지 않는 부스입니다.");
    }

    @Test
    void organizerCanStillReadBoothLinkedToItsPrivateEvent() {
        Booth booth = booth(74L, 102L, privateEvent(17L));
        Member organizer = mock(Member.class);
        when(boothRepository.findByIdWithOwner(74L)).thenReturn(Optional.of(booth));
        when(memberRepository.findById(201L)).thenReturn(Optional.of(organizer));
        when(organizer.getRole()).thenReturn(Role.USER);
        when(eventRoleService.hasOrganizerRole(201L, 17L)).thenReturn(true);

        assertThat(service.getBooth(201L, 74L).getId()).isEqualTo(74L);
    }

    @Test
    void staffCanStillReadBoothLinkedToItsPrivateEvent() {
        Booth booth = booth(76L, 102L, privateEvent(20L));
        Member staff = mock(Member.class);
        when(boothRepository.findByIdWithOwner(76L)).thenReturn(Optional.of(booth));
        when(memberRepository.findById(203L)).thenReturn(Optional.of(staff));
        when(staff.getRole()).thenReturn(Role.USER);
        when(eventRoleService.hasStaffRole(203L, 20L)).thenReturn(true);

        assertThat(service.getBooth(203L, 76L).getId()).isEqualTo(76L);
    }

    @Test
    void adminCanStillReadBoothLinkedToItsPrivateEvent() {
        Booth booth = booth(77L, 102L, privateEvent(21L));
        Member admin = mock(Member.class);
        when(boothRepository.findByIdWithOwner(77L)).thenReturn(Optional.of(booth));
        when(memberRepository.findById(204L)).thenReturn(Optional.of(admin));
        when(admin.getRole()).thenReturn(Role.ADMIN);

        assertThat(service.getBooth(204L, 77L).getId()).isEqualTo(77L);
    }

    @Test
    void publicBoothDoesNotReturnItsPrivateEventSummaryToAnonymousUser() {
        Booth booth = booth(78L, 102L, publicEvent(22L));
        booth.addEvent(privateEvent(23L));
        when(boothRepository.findByIdWithOwner(78L)).thenReturn(Optional.of(booth));

        BoothResponseDto dto = service.getBooth(null, 78L);

        assertThat(dto.getEvents()).extracting("id").containsExactly(22L);
    }

    @Test
    void privateLegacyEventListIsEmptyAndDoesNotQueryBooths() {
        when(eventRepository.findById(18L)).thenReturn(Optional.of(privateEvent(18L)));

        assertThat(service.getByEventId(18L)).contains(List.of());
        verify(boothRepository, never()).findBoothDtosByEventId(18L);
    }

    @Test
    void publicLegacyEventListUsesEventRelationRatherThanMatchingOwnerId() {
        BoothResponseDto linkedBooth = BoothResponseDto.builder()
                .id(91L)
                .ownerId(900L)
                .ownerName("owner")
                .title("Linked booth")
                .build();
        when(eventRepository.findById(19L)).thenReturn(Optional.of(publicEvent(19L)));
        when(boothRepository.findBoothDtosByEventId(19L)).thenReturn(List.of(linkedBooth));

        List<BoothResponseDto> result = service.getByEventId(19L).orElseThrow();

        assertThat(result).singleElement().satisfies(dto -> {
            assertThat(dto.getId()).isEqualTo(91L);
            assertThat(dto.getOwnerId()).isNull();
            assertThat(dto.getOwnerName()).isNull();
        });
        verify(boothRepository).findBoothDtosByEventId(19L);
        verify(boothRepository, never()).findAllByOwnerIdWithOwnerAndEvents(19L);
    }

    @Test
    void missingLegacyEventKeepsTheExistingEmptyListContract() {
        when(eventRepository.findById(404L)).thenReturn(Optional.empty());

        assertThat(service.getByEventId(404L)).contains(List.of());
        verify(boothRepository, never()).findBoothDtosByEventId(404L);
    }

    @Test
    void anonymousCannotListCoOwnersOfPrivateOnlyBooth() {
        Booth booth = booth(79L, 102L, privateEvent(24L));
        when(boothRepository.findById(79L)).thenReturn(Optional.of(booth));

        assertThatThrownBy(() -> service.listCoOwners(null, 79L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("존재하지 않는 부스입니다.");
    }

    @Test
    void boothOwnerCanStillListCoOwnersOfPrivateOnlyBooth() {
        Booth booth = booth(80L, 101L, privateEvent(25L));
        when(boothRepository.findById(80L)).thenReturn(Optional.of(booth));

        assertThat(service.listCoOwners(101L, 80L)).isEmpty();
    }

    private static Booth booth(Long boothId, Long ownerId, Event event) {
        Member owner = mock(Member.class);
        when(owner.getId()).thenReturn(ownerId);
        when(owner.getName()).thenReturn("owner");
        Booth booth = new Booth();
        ReflectionTestUtils.setField(booth, "id", boothId);
        booth.setOwner(owner);
        booth.setName("QA booth");
        booth.setTitle("QA booth");
        booth.setDescription("description");
        booth.addEvent(event);
        return booth;
    }

    private static Event publicEvent(Long id) {
        return event(id, true);
    }

    private static Event privateEvent(Long id) {
        return event(id, false);
    }

    private static Event event(Long id, boolean isPublic) {
        Event event = Event.builder().title("QA event").description("description")
                .startDate(LocalDateTime.of(2030, 1, 1, 10, 0))
                .endDate(LocalDateTime.of(2030, 1, 1, 18, 0))
                .location("QA").status(Status.UPCOMING).isPublic(isPublic).build();
        ReflectionTestUtils.setField(event, "id", id);
        return event;
    }
}
