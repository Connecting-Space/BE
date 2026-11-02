package CS.back.qa.fixture;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import CS.back.domain.board.entity.Board;
import CS.back.domain.board.entity.BoardDocument;
import CS.back.domain.board.repository.BoardMongoRepository;
import CS.back.domain.board.repository.BoardRepository;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothOwnerMemberRepository;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class QaE2eFixtureSeederTest {
    private final MemberRepository members = mock(MemberRepository.class);
    private final EventRepository events = mock(EventRepository.class);
    private final BoothRepository booths = mock(BoothRepository.class);
    private final EventRoleRepository roles = mock(EventRoleRepository.class);
    private final BoothOwnerMemberRepository owners = mock(BoothOwnerMemberRepository.class);
    private final MapLayoutRepository layouts = mock(MapLayoutRepository.class);
    private final BoardRepository boards = mock(BoardRepository.class);
    private final BoardMongoRepository mongo = mock(BoardMongoRepository.class);

    private MockEnvironment environment(boolean includeSecrets) {
        MockEnvironment env = new MockEnvironment(); env.setActiveProfiles("qa-e2e");
        env.withProperty("spring.datasource.url", "jdbc:mysql://mysql:3306/booster_qa_e2e")
                .withProperty("spring.data.mongodb.uri", "mongodb://x@mongo:27017/booster_qa_e2e");
        if (includeSecrets) for (String alias : List.of("visitor", "member", "operator", "organizer", "admin")) env.withProperty("qa." + alias + "-password", "local1!pass");
        return env;
    }
    private QaE2eFixtureSeeder seeder(MockEnvironment env, QaE2eFixtureProperties properties) {
        return new QaE2eFixtureSeeder(env, properties, new BCryptPasswordEncoder(), members, events, booths, roles, owners, layouts, boards, mongo);
    }
    private QaE2eFixtureProperties approved() { return new QaE2eFixtureProperties(true, QaE2eFixtureProperties.APPROVAL, QaE2eFixtureProperties.FINGERPRINT, "booster-qa-e2e", "qa-e2e.invalid"); }
    private QaE2eFixtureProperties publicDetailApproved() { return new QaE2eFixtureProperties(true, QaE2eFixtureProperties.PUBLIC_DETAIL_APPROVAL, QaE2eFixtureProperties.PUBLIC_DETAIL_FINGERPRINT, "booster-qa-e2e", "qa-e2e.invalid", QaE2eFixtureProperties.PUBLIC_DETAIL_VARIANT); }

    @Test void approval_or_profile_contract_failure_does_not_touch_a_repository() {
        QaE2eFixtureProperties denied = new QaE2eFixtureProperties(false, "", QaE2eFixtureProperties.FINGERPRINT, "booster-qa-e2e", "qa-e2e.invalid");
        assertThrows(IllegalStateException.class, () -> seeder(environment(true), denied).seedOnce());
        verify(members, never()).findByEmail(any());
        MockEnvironment wrong = environment(true); wrong.setActiveProfiles("local");
        assertThrows(IllegalStateException.class, () -> seeder(wrong, approved()).seedOnce());
    }

    @Test void missing_secret_is_rejected_before_member_or_fixture_creation() {
        assertThrows(IllegalStateException.class, () -> seeder(environment(false), approved()).seedOnce());
        verify(members, never()).findByEmail(any());
    }

    @Test void approved_seed_uses_bcrypt_and_creates_the_manifest_relationship_shape() {
        when(members.findByEmail(any())).thenReturn(java.util.Optional.empty());
        when(events.findAll()).thenReturn(List.of()); when(booths.findAll()).thenReturn(List.of());
        final long[] memberId = {1};
        when(members.save(any(Member.class))).thenAnswer(invocation -> { Member member = invocation.getArgument(0); ReflectionTestUtils.setField(member, "id", memberId[0]++); return member; });
        when(events.save(any(Event.class))).thenAnswer(invocation -> { Event event = invocation.getArgument(0); ReflectionTestUtils.setField(event, "id", 101L); return event; });
        when(booths.save(any(Booth.class))).thenAnswer(invocation -> { Booth booth = invocation.getArgument(0); ReflectionTestUtils.setField(booth, "id", 201L); return booth; });
        when(boards.save(any(Board.class))).thenAnswer(invocation -> { Board board = invocation.getArgument(0); ReflectionTestUtils.setField(board, "id", 301L); return board; });
        QaE2eFixtureResult result = seeder(environment(true), approved()).seedOnce();
        assertDoesNotThrow(() -> { if (result.memberIds().size() != 5 || result.eventId() != 101L || result.boothId() != 201L) throw new AssertionError(); });
        assertEquals(QaE2eFixtureProperties.BASELINE_VARIANT, result.variant());
        assertEquals(QaE2eFixtureProperties.FINGERPRINT, result.fixtureFingerprint());
        ArgumentCaptor<Event> eventsSaved = ArgumentCaptor.forClass(Event.class); verify(events, times(2)).save(eventsSaved.capture());
        assertFalse(eventsSaved.getAllValues().get(0).getIsPublic());
        ArgumentCaptor<Member> memberCaptor = ArgumentCaptor.forClass(Member.class); verify(members, times(5)).save(memberCaptor.capture());
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        for (Member member : memberCaptor.getAllValues()) org.junit.jupiter.api.Assertions.assertTrue(encoder.matches("local1!pass", member.getPassword()));
        ArgumentCaptor<BoardDocument> document = ArgumentCaptor.forClass(BoardDocument.class); verify(mongo).save(document.capture());
        org.junit.jupiter.api.Assertions.assertEquals(301L, document.getValue().getMysqlId());
        verify(roles).save(any()); verify(owners).save(any()); verify(layouts).save(any());
    }

    @Test void public_detail_variant_creates_a_public_event_linked_to_exactly_its_booth_without_board_or_mongo_writes() {
        when(members.findByEmail(any())).thenReturn(java.util.Optional.empty());
        when(events.findAll()).thenReturn(List.of()); when(booths.findAll()).thenReturn(List.of());
        final long[] memberId = {1};
        when(members.save(any(Member.class))).thenAnswer(invocation -> { Member member = invocation.getArgument(0); ReflectionTestUtils.setField(member, "id", memberId[0]++); return member; });
        when(events.save(any(Event.class))).thenAnswer(invocation -> { Event event = invocation.getArgument(0); ReflectionTestUtils.setField(event, "id", 401L); return event; });
        when(booths.save(any(Booth.class))).thenAnswer(invocation -> { Booth booth = invocation.getArgument(0); ReflectionTestUtils.setField(booth, "id", 501L); return booth; });

        QaE2eFixtureResult result = seeder(environment(true), publicDetailApproved()).seedOnce();

        assertEquals(401L, result.eventId()); assertEquals(501L, result.boothId());
        assertEquals(0L, result.boardId()); assertEquals(null, result.mongoBoardId());
        assertEquals(QaE2eFixtureProperties.PUBLIC_DETAIL_VARIANT, result.variant());
        assertEquals(QaE2eFixtureProperties.PUBLIC_DETAIL_FINGERPRINT, result.fixtureFingerprint());
        ArgumentCaptor<Event> eventsSaved = ArgumentCaptor.forClass(Event.class); verify(events, times(2)).save(eventsSaved.capture());
        Event persisted = eventsSaved.getAllValues().get(1);
        assertTrue(persisted.getIsPublic());
        assertEquals(QaE2eFixtureSeeder.PUBLIC_DETAIL_EVENT_TITLE, persisted.getTitle());
        assertEquals(1, persisted.getBooths().size());
        assertEquals(QaE2eFixtureSeeder.PUBLIC_DETAIL_BOOTH_NAME, persisted.getBooths().iterator().next().getName());
        verify(boards, never()).save(any()); verify(mongo, never()).save(any());
    }

    @Test void public_detail_variant_refuses_strict_database_before_any_repository_access() {
        MockEnvironment strict = environment(true);
        strict.setProperty("spring.datasource.url", "jdbc:mysql://mysql:3306/booster_qa_mutation");
        assertThrows(IllegalStateException.class, () -> seeder(strict, publicDetailApproved()).seedOnce());
        verify(members, never()).findByEmail(any());
    }
}
