package CS.back.global.init;

import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleType;
import CS.back.domain.event.entity.Status;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.member.entity.Gender;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final MemberRepository memberRepository;
    private final EventRepository eventRepository;
    private final BoothRepository boothRepository;
    private final EventRoleRepository eventRoleRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (memberRepository.count() > 0) {
            return;
        }

        // 1. Create Users
        Member user1 = Member.createMember(
                "user1@example.com",
                passwordEncoder.encode("password"),
                "김민수",
                "서울시 강남구",
                Gender.MALE,
                "1990-01-01");

        Member user2 = Member.createMember(
                "user2@example.com",
                passwordEncoder.encode("password"),
                "이지은",
                "서울시 서초구",
                Gender.FEMALE,
                "1992-02-02");

        Member user3 = Member.createMember(
                "user3@example.com",
                passwordEncoder.encode("password"),
                "박서연",
                "서울시 송파구",
                Gender.FEMALE,
                "1995-05-05");

        memberRepository.save(user1);
        memberRepository.save(user2);
        memberRepository.save(user3);

        // 2. Create Events
        Event event1 = Event.builder()
                .title("2025 컴퓨터공학과 캡스톤 디자인 전시회")
                .description("학생들의 창의적인 아이디어와 기술력이 집약된 졸업 작품을 한자리에서 만나보세요.")
                .startDate("2025-10-20T09:00:00")
                .endDate("2025-10-23T18:00:00")
                .location("서울대학교 공과대학 1호관")
                .status(Status.ONGOING)
                .titleImage("https://images.unsplash.com/photo-1540575467063-178a50c2df87?w=800")
                .build();

        Event event2 = Event.builder()
                .title("한강 플리마켓 가을 축제")
                .description("수제 공예품, 빈티지 아이템, 핸드메이드 제품을 만나볼 수 있는 가을 플리마켓입니다.")
                .startDate("2025-10-30T10:00:00")
                .endDate("2025-10-30T19:00:00")
                .location("한강공원 여의도 지구")
                .status(Status.UPCOMING)
                .titleImage("https://images.unsplash.com/photo-1441984904996-e0b6ba687e04?w=800")
                .build();

        eventRepository.save(event1);
        eventRepository.save(event2);

        // 3. Create Event Roles (Hosts)
        // User 1 hosts Event 1
        EventRole role1 = EventRole.of(user1, event1, EventRoleType.ORGANIZER);
        eventRoleRepository.save(role1);

        // User 2 hosts Event 2
        EventRole role2 = EventRole.of(user2, event2, EventRoleType.ORGANIZER);
        eventRoleRepository.save(role2);

        // User 3 participates in Event 1
        EventRole role3 = EventRole.of(user3, event1, EventRoleType.VISITOR);
        eventRoleRepository.save(role3);

        // 4. Create Booths
        Booth booth1 = new Booth();
        booth1.setName("AI 기반 스마트 홈 시스템");
        booth1.setTitle("AI 기반 스마트 홈 시스템");
        booth1.setDescription("인공지능을 활용한 차세대 스마트 홈 컨트롤 시스템입니다.");
        booth1.setTitleImage("https://images.unsplash.com/photo-1558002038-1055907df827?w=800");
        booth1.setEvent(event1);
        boothRepository.save(booth1);

        Booth booth2 = new Booth();
        booth2.setName("친환경 패션 디자인 컬렉션");
        booth2.setTitle("친환경 패션 디자인 컬렉션");
        booth2.setDescription("재활용 소재를 활용한 지속 가능한 패션 디자인 프로젝트입니다.");
        booth2.setTitleImage("https://images.unsplash.com/photo-1490481651871-ab68de25d43d?w=800");
        booth2.setEvent(event1);
        boothRepository.save(booth2);

        Booth booth3 = new Booth();
        booth3.setName("핸드메이드 가죽 공예");
        booth3.setTitle("핸드메이드 가죽 공예");
        booth3.setDescription("이탈리아 베지터블 가죽으로 한 땀 한 땀 정성스럽게 만든 지갑, 가방, 액세서리를 선보입니다.");
        booth3.setTitleImage("https://images.unsplash.com/photo-1506806732259-39c2d0268443?w=800");
        booth3.setEvent(event2);
        boothRepository.save(booth3);
    }
}
