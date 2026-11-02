package CS.back.qa.fixture;

import CS.back.domain.board.entity.Board;
import CS.back.domain.board.entity.BoardDocument;
import CS.back.domain.board.entity.BoardScope;
import CS.back.domain.board.repository.BoardMongoRepository;
import CS.back.domain.board.repository.BoardRepository;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.entity.BoothClaimStatus;
import CS.back.domain.booth.entity.BoothOwnerMember;
import CS.back.domain.booth.entity.BoothOwnerRoleType;
import CS.back.domain.booth.repository.BoothOwnerMemberRepository;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleType;
import CS.back.domain.event.entity.Status;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.map.entity.MapLayout;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.member.entity.Gender;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.repository.MemberRepository;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * qa-e2e 전용 fixture 작성기. 일반 profile에서는 Bean이 존재하지 않으며, runner의 명시적 단회
 * 승인 외에는 호출되지 않는다. Mongo 문서는 JPA transaction 밖이므로 실패 시 이 클래스가 생성한
 * 문서만 삭제한다.
 */
@Service
@Profile("qa-e2e")
public class QaE2eFixtureSeeder {
    private static final String PROJECT = "booster-qa-e2e";
    private static final String MYSQL = "booster_qa_e2e";
    private static final String MONGO = "booster_qa_e2e";
    static final String EVENT_TITLE = "qa-e2e:mutation-event";
    static final String BOOTH_NAME = "qa-e2e:mutation-booth";
    static final String PUBLIC_DETAIL_EVENT_TITLE = "qa-e2e:public-detail-event";
    static final String PUBLIC_DETAIL_BOOTH_NAME = "qa-e2e:public-detail-booth";

    private final Environment environment;
    private final QaE2eFixtureProperties properties;
    private final PasswordEncoder passwordEncoder;
    private final MemberRepository members;
    private final EventRepository events;
    private final BoothRepository booths;
    private final EventRoleRepository eventRoles;
    private final BoothOwnerMemberRepository boothOwners;
    private final MapLayoutRepository layouts;
    private final BoardRepository boards;
    private final BoardMongoRepository mongoBoards;

    public QaE2eFixtureSeeder(Environment environment, QaE2eFixtureProperties properties, PasswordEncoder passwordEncoder,
            MemberRepository members, EventRepository events, BoothRepository booths, EventRoleRepository eventRoles,
            BoothOwnerMemberRepository boothOwners, MapLayoutRepository layouts, BoardRepository boards, BoardMongoRepository mongoBoards) {
        this.environment = environment; this.properties = properties; this.passwordEncoder = passwordEncoder;
        this.members = members; this.events = events; this.booths = booths; this.eventRoles = eventRoles;
        this.boothOwners = boothOwners; this.layouts = layouts; this.boards = boards; this.mongoBoards = mongoBoards;
    }

    @Transactional
    public QaE2eFixtureResult seedOnce() {
        FixtureSpec spec = assertExecutionContract();
        Map<String, Member> seededMembers = loadOrCreateMembers();
        Event event = findEvent(spec);
        Booth booth = findBooth(spec);
        if (event != null || booth != null) {
            if (event == null || booth == null) throw new IllegalStateException("qa-e2e fixture is partially present; refusing mixed-state seed");
            return verifyExisting(spec, seededMembers, event, booth);
        }
        String mongoId = null;
        try {
            event = createEvent(spec);
            booth = createBooth(spec, seededMembers.get("operator"));
            event.addBooth(booth); events.save(event);
            eventRoles.save(EventRole.of(seededMembers.get("organizer"), event, EventRoleType.ORGANIZER));
            BoothOwnerMember owner = new BoothOwnerMember(); owner.setBooth(booth); owner.setMember(seededMembers.get("operator")); owner.setRoleType(BoothOwnerRoleType.PRIMARY_OWNER); boothOwners.save(owner);
            MapLayout layout = MapLayout.builder().event(event).mapJson("{\"nodes\":[],\"edges\":[]}").build(); layouts.save(layout);
            if (spec.requiresBoard()) {
                Board board = new Board(); mongoId = UUID.randomUUID().toString(); board.setMongoId(mongoId); board.setAuthor(seededMembers.get("operator")); board.setBooth(booth); board.setScope(BoardScope.BOOTH); board.setCommentsEnabled(true); board.setPublic(true); board = boards.save(board);
                mongoBoards.save(new BoardDocument(mongoId, board.getId(), "qa-e2e:mutation-board", null, List.of(new BoardDocument.ContentDto("Text", "qa-e2e", null, null))));
                return result(false, spec, seededMembers, event, booth, board, mongoId);
            }
            return result(false, spec, seededMembers, event, booth, null, null);
        } catch (RuntimeException error) {
            if (mongoId != null) mongoBoards.deleteById(mongoId);
            throw error;
        }
    }

    private FixtureSpec assertExecutionContract() {
        FixtureSpec spec = FixtureSpec.from(properties);
        if (!properties.enabled() || !spec.approval().equals(properties.approval())) throw new IllegalStateException("qa-e2e fixture seed requires explicit single-use approval");
        if (!spec.fingerprint().equals(properties.fingerprint())) throw new IllegalStateException("qa-e2e fixture fingerprint is not approved");
        if (!PROJECT.equals(properties.composeProject()) || !"qa-e2e.invalid".equals(properties.emailDomain())) throw new IllegalStateException("qa-e2e compose project or email namespace is invalid");
        if (!environment.matchesProfiles("qa-e2e") || environment.getActiveProfiles().length != 1) throw new IllegalStateException("qa-e2e fixture seed requires the qa-e2e profile alone");
        if (!environment.getProperty("spring.datasource.url", "").contains("//mysql:3306/" + MYSQL) || !environment.getProperty("spring.data.mongodb.uri", "").contains("@mongo:27017/" + MONGO)) throw new IllegalStateException("qa-e2e fixture target is not the approved database pair");
        for (String alias : List.of("visitor", "member", "operator", "organizer", "admin")) if (!StringUtils.hasText(environment.getProperty("qa." + alias + "-password"))) throw new IllegalStateException("qa-e2e fixture password secret is missing: " + alias);
        return spec;
    }

    private Map<String, Member> loadOrCreateMembers() {
        Map<String, Member> result = new LinkedHashMap<>();
        for (String alias : List.of("visitor", "member", "operator", "organizer", "admin")) {
            String email = alias + "@" + properties.emailDomain();
            Member existing = members.findByEmail(email).orElse(null);
            if (existing != null) { result.put(alias, existing); continue; }
            Role role = "admin".equals(alias) ? Role.ADMIN : Role.USER;
            Member member = role == Role.ADMIN
                    ? Member.createAdmin(email, passwordEncoder.encode(environment.getProperty("qa." + alias + "-password")), "qa-e2e-" + alias, "qa-e2e", Gender.OTHER, "2000-01-01", null)
                    : Member.createMember(email, passwordEncoder.encode(environment.getProperty("qa." + alias + "-password")), "qa-e2e-" + alias, "qa-e2e", Gender.OTHER, "2000-01-01", null);
            member.assignSignupDedupKey("qa-e2e:" + alias); result.put(alias, members.save(member));
        }
        return result;
    }
    private Event createEvent(FixtureSpec spec) { return events.save(Event.builder().title(spec.eventTitle()).description("qa-e2e fixture").startDate(LocalDateTime.of(2030,1,1,0,0)).endDate(LocalDateTime.of(2030,1,2,0,0)).status(Status.UPCOMING).location("qa-e2e").isPublic(spec.publicEvent()).build()); }
    private Booth createBooth(FixtureSpec spec, Member owner) { Booth booth = new Booth(); booth.setName(spec.boothName()); booth.setTitle(spec.boothName()); booth.setDescription("qa-e2e fixture"); booth.setOwner(owner); booth.setClaimStatus(BoothClaimStatus.CLAIMED); return booths.save(booth); }
    private Event findEvent(FixtureSpec spec) { return events.findAll().stream().filter(item -> spec.eventTitle().equals(item.getTitle())).findFirst().orElse(null); }
    private Booth findBooth(FixtureSpec spec) { return booths.findAll().stream().filter(item -> spec.boothName().equals(item.getName())).findFirst().orElse(null); }
    private QaE2eFixtureResult verifyExisting(FixtureSpec spec, Map<String, Member> membersByAlias, Event event, Booth booth) {
        if (!eventRoles.existsByEventIdAndMemberIdAndRole(event.getId(), membersByAlias.get("organizer").getId(), EventRoleType.ORGANIZER) || !boothOwners.existsByBoothMemberAndRole(booth.getId(), membersByAlias.get("operator").getId(), BoothOwnerRoleType.PRIMARY_OWNER) || layouts.findByEventId(event.getId()).isEmpty()) throw new IllegalStateException("qa-e2e fixture is incomplete; refusing implicit repair");
        if (!Boolean.valueOf(spec.publicEvent()).equals(event.getIsPublic()) || !event.getBooths().contains(booth)) throw new IllegalStateException("qa-e2e fixture visibility or Event-Booth relationship is incomplete");
        if (!spec.requiresBoard()) return result(true, spec, membersByAlias, event, booth, null, null);
        Board board = boards.findByBoothId(booth.getId()).stream().filter(item -> item.getMongoId() != null && mongoBoards.existsById(item.getMongoId())).findFirst().orElseThrow(() -> new IllegalStateException("qa-e2e Mongo board reference is missing"));
        return result(true, spec, membersByAlias, event, booth, board, board.getMongoId());
    }
    private QaE2eFixtureResult result(boolean reused, FixtureSpec spec, Map<String, Member> membersByAlias, Event event, Booth booth, Board board, String mongoId) { return new QaE2eFixtureResult(reused, membersByAlias.entrySet().stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, item -> item.getValue().getId())), event.getId(), booth.getId(), board == null ? 0L : board.getId(), mongoId, spec.variant(), spec.fingerprint()); }

    private record FixtureSpec(String variant, String approval, String fingerprint, String eventTitle, String boothName, boolean publicEvent, boolean requiresBoard) {
        static FixtureSpec from(QaE2eFixtureProperties properties) {
            return switch (properties.normalizedVariant()) {
                case QaE2eFixtureProperties.BASELINE_VARIANT -> new FixtureSpec(QaE2eFixtureProperties.BASELINE_VARIANT, QaE2eFixtureProperties.APPROVAL, QaE2eFixtureProperties.FINGERPRINT, EVENT_TITLE, BOOTH_NAME, false, true);
                case QaE2eFixtureProperties.PUBLIC_DETAIL_VARIANT -> new FixtureSpec(QaE2eFixtureProperties.PUBLIC_DETAIL_VARIANT, QaE2eFixtureProperties.PUBLIC_DETAIL_APPROVAL, QaE2eFixtureProperties.PUBLIC_DETAIL_FINGERPRINT, PUBLIC_DETAIL_EVENT_TITLE, PUBLIC_DETAIL_BOOTH_NAME, true, false);
                default -> throw new IllegalStateException("qa-e2e fixture variant is not approved");
            };
        }
    }
}
