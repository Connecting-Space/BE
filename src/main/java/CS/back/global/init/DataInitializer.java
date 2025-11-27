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
                // 5. Create Hansung Festival
                createHansungFestival(user1);
        }

        private void createHansungFestival(Member host) {
                Event festival = Event.builder()
                                .title("2025학년도 2학기 한성 SW중심대학 페스티벌")
                                .description("오늘의 상상대로, 내일은 탄탄대로! 한성대학교 SW중심대학 사업단에서 주최하는 2025학년도 2학기 SW 페스티벌입니다. 캡스톤 디자인, 기업 연계 프로젝트, 코딩 경진대회 등 다양한 학생들의 성과물을 만나보세요.")
                                .startDate("2025-11-28T10:00:00")
                                .endDate("2025-11-28T17:00:00")
                                .location("한성대학교 낙산관")
                                .status(Status.UPCOMING)
                                .titleImage("https://images.unsplash.com/photo-1517245386807-bb43f82c33c4?w=800")
                                .build();

                eventRepository.save(festival);

                EventRole role = EventRole.of(host, festival, EventRoleType.ORGANIZER);
                eventRoleRepository.save(role);

                // Booths based on the layout image
                // 1. Capstone (Orange)
                createBooth(festival, "기업연계SW캡스톤", "기업연계 SW 캡스톤 프로젝트 전시",
                                "다양한 기업과 협력하여 진행한 SW 캡스톤 디자인 프로젝트의 결과물을 전시합니다.", "capstone",
                                "https://images.unsplash.com/photo-1531482615713-2afd69097998?w=800");
                createBooth(festival, "모바일시스템", "모바일 시스템 공학 트랙 전시", "안드로이드 및 iOS 기반의 혁신적인 모바일 애플리케이션 프로젝트를 소개합니다.",
                                "capstone", "https://images.unsplash.com/photo-1512941937669-90a1b58e7e9c?w=800");
                createBooth(festival, "XR온캠퍼스", "XR 온캠퍼스 가상현실 체험", "최신 VR/AR 기술을 활용한 캠퍼스 투어 및 교육용 콘텐츠를 직접 체험해보세요.",
                                "capstone", "https://images.unsplash.com/photo-1592478411213-61535f94e076?w=800");

                // 2. SW Linked (Grey)
                createBooth(festival, "SW연계전공", "SW 연계 전공 프로젝트", "인문, 사회, 예술 등 다양한 분야와 SW를 융합한 창의적인 프로젝트를 전시합니다.",
                                "sw-linked", "https://images.unsplash.com/photo-1573164713988-8665fc963095?w=800");

                // 3. AI (Yellow)
                createBooth(festival, "AI클라우드온캠퍼스", "AI 클라우드 온캠퍼스 인턴십",
                                "클라우드 컴퓨팅과 AI 기술을 활용한 기업 연계 인턴십 프로젝트 성과를 공유합니다.", "ai",
                                "https://images.unsplash.com/photo-1485827404703-89b55fcc595e?w=800");
                createBooth(festival, "AI응용학과", "AI 응용학과 졸업 작품", "딥러닝, 머신러닝 기술을 응용한 실생활 문제 해결 솔루션을 선보입니다.", "ai",
                                "https://images.unsplash.com/photo-1677442136019-21780ecad995?w=800");

                // 4. Coding (Green)
                createBooth(festival, "바이브코딩경진우수팀", "바이브 코딩 경진대회 우수작",
                                "교내 코딩 경진대회에서 우수한 성적을 거둔 팀들의 알고리즘 및 프로젝트를 소개합니다.", "coding",
                                "https://images.unsplash.com/photo-1587620962725-abab7fe55159?w=800");

                // 5. Security (Purple)
                createBooth(festival, "융합보안학과", "융합보안학과 프로젝트", "네트워크 보안, 시스템 보안, 블록체인 등 최신 보안 기술을 적용한 프로젝트를 전시합니다.",
                                "security", "https://images.unsplash.com/photo-1555949963-ff9fe0c870eb?w=800");
                createBooth(festival, "사전/현장", "사전 및 현장 등록 데스크", "페스티벌 참가 등록 및 안내를 위한 데스크입니다.", "info",
                                "https://images.unsplash.com/photo-1517048676732-d65bc937f952?w=800");
        }

        private void createBooth(Event event, String name, String title, String description, String category,
                        String imageUrl) {
                Booth booth = new Booth();
                booth.setName(name);
                booth.setTitle(title);
                booth.setDescription(description);
                booth.setCategory(category);
                booth.setTitleImage(imageUrl);
                booth.setEvent(event);
                boothRepository.save(booth);
        }
}
