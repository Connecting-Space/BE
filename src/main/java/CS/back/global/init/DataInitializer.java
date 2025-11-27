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
                                "박한빈",
                                "서울시 강남구",
                                Gender.MALE,
                                "1990-01-01");

                Member user2 = Member.createMember(
                                "user2@example.com",
                                passwordEncoder.encode("password"),
                                "이한준",
                                "서울시 서초구",
                                Gender.MALE,
                                "1992-02-02");

                Member user3 = Member.createMember(
                                "user3@example.com",
                                passwordEncoder.encode("password"),
                                "이석우",
                                "서울시 송파구",
                                Gender.MALE,
                                "1995-05-05");

                memberRepository.save(user1);
                memberRepository.save(user2);
                memberRepository.save(user3);

                // 1. Create Hansung Festival (Prioritized)
                createHansungFestival(user1);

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

        private void createHansungFestival(Member host) {
                String mapLayout = createHansungFestivalMapLayout();
                Event festival = Event.builder()
                                .title("2025학년도 2학기 한성 SW중심대학 페스티벌")
                                .description("오늘의 상상대로, 내일은 탄탄대로! 한성대학교 SW중심대학 사업단에서 주최하는 2025학년도 2학기 SW 페스티벌입니다. 캡스톤 디자인, 기업 연계 프로젝트, 코딩 경진대회 등 다양한 학생들의 성과물을 만나보세요.")
                                .startDate("2025-11-28T10:00:00")
                                .endDate("2025-11-28T17:00:00")
                                .location("한성대학교 낙산관")
                                .status(Status.UPCOMING)
                                .titleImage("/hansung-festival-poster.png")
                                .mapLayout(mapLayout)
                                .build();

                eventRepository.save(festival);

                EventRole role = EventRole.of(host, festival, EventRoleType.ORGANIZER);
                eventRoleRepository.save(role);

                // 1. Top Row (Capstone - Blue)
                createBooth(festival, "기업연계SW캡스톤1", "스마트 팩토리 모니터링 시스템", "IoT 센서를 활용한 실시간 공장 설비 모니터링 및 예지 보전 솔루션",
                                "capstone", "https://images.unsplash.com/photo-1581091226825-a6a2a5aee158?w=800");
                createBooth(festival, "기업연계SW캡스톤2", "블록체인 기반 투표 시스템", "투명하고 위변조가 불가능한 블록체인 기반의 전자 투표 시스템", "capstone",
                                "https://images.unsplash.com/photo-1639762681485-074b7f938ba0?w=800");
                createBooth(festival, "기업연계SW캡스톤3", "AI 법률 상담 챗봇", "판례 데이터를 학습하여 법률 상담을 제공하는 생성형 AI 챗봇", "capstone",
                                "https://images.unsplash.com/photo-1531746790731-6c087fecd65a?w=800");

                // 2. Left Column (Capstone - Blue)
                createBooth(festival, "모바일시스템1", "AR 캠퍼스 내비게이션", "증강현실 기술을 활용하여 캠퍼스 내 길찾기를 도와주는 모바일 앱", "capstone",
                                "https://images.unsplash.com/photo-1551288049-bebda4e38f71?w=800");
                createBooth(festival, "모바일시스템2", "시각장애인을 위한 보행 보조 앱", "카메라와 음성 인식을 통해 장애물을 감지하고 안내하는 앱", "capstone",
                                "https://images.unsplash.com/photo-1519389950473-47ba0277781c?w=800");

                // 3. Center Blocks
                // Top-Left (Teal - SW Linked)
                createBooth(festival, "SW연계전공1", "디지털 휴먼 제작 프로젝트", "언리얼 엔진을 활용한 초실감형 디지털 휴먼 제작 및 모션 캡처 시연", "sw-linked",
                                "https://images.unsplash.com/photo-1617802690992-15d93263d3a9?w=800");
                createBooth(festival, "SW연계전공2", "인터랙티브 미디어 아트", "관람객의 동작에 반응하는 미디어 아트 전시", "sw-linked",
                                "https://images.unsplash.com/photo-1550684848-fac1c5b4e853?w=800");
                // 1. Capstone Booths (35 booths)
                for (int i = 1; i <= 35; i++) {
                        createBooth(festival, "Company Linked SW Capstone Design " + i, "Capstone " + i,
                                        "Description for Capstone " + i,
                                        "capstone",
                                        "https://images.unsplash.com/photo-1531482615713-2afd69097998?ixlib=rb-4.0.3&auto=format&fit=crop&w=1770&q=80");
                }

                // 2. AI Booths (9 booths)
                for (int i = 1; i <= 9; i++) {
                        createBooth(festival, "AI / Cloud On-Campus Internship " + i, "AI " + i,
                                        "Description for AI " + i, "ai",
                                        "https://images.unsplash.com/photo-1485827404703-89b55fcc595e?ixlib=rb-4.0.3&auto=format&fit=crop&w=1770&q=80");
                }

                // 3. Coding Booths (3 booths)
                for (int i = 1; i <= 3; i++) {
                        createBooth(festival, "Vibe Coding Competition Winner " + i, "Coding " + i,
                                        "Description for Coding " + i,
                                        "coding",
                                        "https://images.unsplash.com/photo-1461749280684-dccba630e2f6?ixlib=rb-4.0.3&auto=format&fit=crop&w=1769&q=80");
                }

                // 4. Security Booths (9 booths)
                for (int i = 1; i <= 9; i++) {
                        createBooth(festival, "Convergence Security Department " + i, "Security " + i,
                                        "Description for Security " + i,
                                        "security",
                                        "https://images.unsplash.com/photo-1555949963-ff9fe0c870eb?ixlib=rb-4.0.3&auto=format&fit=crop&w=1770&q=80");
                }

                // 5. SW Linked Booths (17 booths)
                for (int i = 1; i <= 17; i++) {
                        createBooth(festival, "SW Linked Major " + i, "SW Linked " + i,
                                        "Description for SW Linked " + i,
                                        "sw-linked",
                                        "https://images.unsplash.com/photo-1517694712202-14dd9538aa97?ixlib=rb-4.0.3&auto=format&fit=crop&w=1770&q=80");
                }

                // 6. Registration Booths (2 booths)
                createBooth(festival, "Pre-Registration", "Pre-Reg", "Pre-registration booth", "info",
                                "https://images.unsplash.com/photo-1517048676732-d65bc937f952?ixlib=rb-4.0.3&auto=format&fit=crop&w=1770&q=80");
                createBooth(festival, "On-Site Registration", "On-Site Reg", "On-site registration booth", "info",
                                "https://images.unsplash.com/photo-1517048676732-d65bc937f952?ixlib=rb-4.0.3&auto=format&fit=crop&w=1770&q=80");

                // 7. Overseas Booths (7 booths)
                for (int i = 1; i <= 7; i++) {
                        createBooth(festival, "Overseas Training " + i, "Overseas " + i,
                                        "Description for Overseas " + i,
                                        "overseas",
                                        "https://images.unsplash.com/photo-1523240795612-9a054b0db644?ixlib=rb-4.0.3&auto=format&fit=crop&w=1770&q=80");
                }
        }

        private String createHansungFestivalMapLayout() {
                StringBuilder sb = new StringBuilder();
                sb.append("{");
                sb.append("\"venue\": {\"type\": \"polygon\", \"points\": [0, 0, 900, 0, 900, 600, 0, 600], \"width\": 900, \"height\": 600},");
                sb.append("\"booths\": [");

                // Top Row (14-01) - Blue
                int startX = 100;
                int startY = 50;
                int size = 40;
                for (int i = 0; i < 14; i++) {
                        int num = 14 - i;
                        String title = num < 10 ? "0" + num : String.valueOf(num);
                        sb.append(String.format(
                                        "{\"id\": \"t%d\", \"x\": %d, \"y\": %d, \"width\": %d, \"height\": %d, \"rotation\": 0, \"title\": \"%s\", \"category\": \"capstone\", \"linkedBoothId\": \"%d\"},",
                                        i, startX + (i * size), startY, size, size, title, i + 1));
                }

                // Left Column (15-22) - Blue
                startX = 50;
                startY = 90;
                for (int i = 0; i < 8; i++) {
                        int num = 15 + i;
                        sb.append(String.format(
                                        "{\"id\": \"l%d\", \"x\": %d, \"y\": %d, \"width\": %d, \"height\": %d, \"rotation\": 0, \"title\": \"%d\", \"category\": \"capstone\", \"linkedBoothId\": \"%d\"},",
                                        i, startX, startY + (i * size), size, size, num, 15 + i));
                }

                // Bottom Row (23-35) - Blue
                startX = 150;
                startY = 500;
                for (int i = 0; i < 13; i++) {
                        int num = 23 + i;
                        sb.append(String.format(
                                        "{\"id\": \"b%d\", \"x\": %d, \"y\": %d, \"width\": %d, \"height\": %d, \"rotation\": 0, \"title\": \"%d\", \"category\": \"capstone\", \"linkedBoothId\": \"%d\"},",
                                        i, startX + (i * size), startY, size, size, num, 23 + i));
                }

                // Center Top Left (66-70, 65-61) - Teal
                startX = 150;
                startY = 180;
                for (int i = 0; i < 5; i++) {
                        sb.append(String.format(
                                        "{\"id\": \"ctl1_%d\", \"x\": %d, \"y\": %d, \"width\": %d, \"height\": %d, \"rotation\": 0, \"title\": \"%d\", \"category\": \"sw-linked\", \"linkedBoothId\": \"0\"},",
                                        i, startX + (i * size), startY, size, size, 66 + i));
                        sb.append(String.format(
                                        "{\"id\": \"ctl2_%d\", \"x\": %d, \"y\": %d, \"width\": %d, \"height\": %d, \"rotation\": 0, \"title\": \"%d\", \"category\": \"sw-linked\", \"linkedBoothId\": \"0\"},",
                                        i, startX + (i * size), startY + size, size, size, 65 - i));
                }

                // Center Top Right (71-75, 60-56) - Green/Yellow
                startX = 450;
                startY = 180;
                for (int i = 0; i < 5; i++) {
                        String catTop = i == 0 ? "coding" : "ai"; // 71 is Green, others Yellow
                        String catBottom = i == 0 ? "coding" : "ai"; // 60 is Green, others Yellow
                        sb.append(String.format(
                                        "{\"id\": \"ctr1_%d\", \"x\": %d, \"y\": %d, \"width\": %d, \"height\": %d, \"rotation\": 0, \"title\": \"%d\", \"category\": \"%s\", \"linkedBoothId\": \"0\"},",
                                        i, startX + (i * size), startY, size, size, 71 + i, catTop));
                        sb.append(String.format(
                                        "{\"id\": \"ctr2_%d\", \"x\": %d, \"y\": %d, \"width\": %d, \"height\": %d, \"rotation\": 0, \"title\": \"%d\", \"category\": \"%s\", \"linkedBoothId\": \"0\"},",
                                        i, startX + (i * size), startY + size, size, size, 60 - i, catBottom));
                }

                // Center Bottom Left (46-50, 45-41) - Teal/Blue
                startX = 150;
                startY = 350;
                for (int i = 0; i < 5; i++) {
                        sb.append(String.format(
                                        "{\"id\": \"cbl1_%d\", \"x\": %d, \"y\": %d, \"width\": %d, \"height\": %d, \"rotation\": 0, \"title\": \"%d\", \"category\": \"sw-linked\", \"linkedBoothId\": \"0\"},",
                                        i, startX + (i * size), startY, size, size, 46 + i));
                        String catBottom = i < 3 ? "capstone" : "sw-linked"; // 45-43 Blue, 42-41 Teal
                        sb.append(String.format(
                                        "{\"id\": \"cbl2_%d\", \"x\": %d, \"y\": %d, \"width\": %d, \"height\": %d, \"rotation\": 0, \"title\": \"%d\", \"category\": \"%s\", \"linkedBoothId\": \"0\"},",
                                        i, startX + (i * size), startY + size, size, size, 45 - i, catBottom));
                }

                // Center Bottom Right (51-55, 40-36) - Green/Purple
                startX = 450;
                startY = 350;
                for (int i = 0; i < 5; i++) {
                        String catTop = i == 0 ? "coding" : "security"; // 51 Green, others Purple
                        String catBottom = "security"; // All Purple
                        sb.append(String.format(
                                        "{\"id\": \"cbr1_%d\", \"x\": %d, \"y\": %d, \"width\": %d, \"height\": %d, \"rotation\": 0, \"title\": \"%d\", \"category\": \"%s\", \"linkedBoothId\": \"0\"},",
                                        i, startX + (i * size), startY, size, size, 51 + i, catTop));
                        sb.append(String.format(
                                        "{\"id\": \"cbr2_%d\", \"x\": %d, \"y\": %d, \"width\": %d, \"height\": %d, \"rotation\": 0, \"title\": \"%d\", \"category\": \"%s\", \"linkedBoothId\": \"0\"},",
                                        i, startX + (i * size), startY + size, size, size, 40 - i, catBottom));
                }

                // Right Side - Overseas (Red) & Registration (Purple)
                sb.append("{\"id\": \"overseas_main\", \"x\": 750, \"y\": 200, \"width\": 30, \"height\": 250, \"rotation\": 0, \"title\": \"해외연수 부스\", \"category\": \"overseas\", \"linkedBoothId\": \"0\"},");
                sb.append("{\"id\": \"registration_main\", \"x\": 810, \"y\": 200, \"width\": 40, \"height\": 150, \"rotation\": 0, \"title\": \"등록부스\", \"category\": \"info\", \"linkedBoothId\": \"0\"}");

                sb.append("],"); // End booths

                // Labels
                sb.append("\"labels\": [");
                sb.append("{\"text\": \"부스배치도(체육관)\", \"x\": 350, \"y\": 20, \"fontSize\": 20, \"fill\": \"#000000\", \"fontStyle\": \"bold\"},");
                // Top Left (Center 325)
                sb.append("{\"text\": \"기업연계SW캡스톤디자인\", \"x\": 250, \"y\": 135, \"fontSize\": 14, \"fill\": \"#1e40af\", \"fontStyle\": \"bold\"},");
                // Top Right (Center 675)
                sb.append("{\"text\": \"AI/클라우드온캠퍼스인턴십\", \"x\": 600, \"y\": 135, \"fontSize\": 14, \"fill\": \"#1e40af\", \"fontStyle\": \"bold\"},");

                // Left Column (Center Y 300)
                sb.append("{\"text\": \"기업연계SW\", \"x\": 130, \"y\": 290, \"fontSize\": 12, \"fill\": \"#1e40af\", \"fontStyle\": \"bold\"},");
                sb.append("{\"text\": \"캡스톤디자인\", \"x\": 130, \"y\": 305, \"fontSize\": 12, \"fill\": \"#1e40af\", \"fontStyle\": \"bold\"},");

                // Center Blocks
                sb.append("{\"text\": \"SW연계전공\", \"x\": 225, \"y\": 345, \"fontSize\": 12, \"fill\": \"#0d9488\", \"fontStyle\": \"bold\"},");
                sb.append("{\"text\": \"바이브코딩경진대회수상팀\", \"x\": 475, \"y\": 325, \"fontSize\": 11, \"fill\": \"#16a34a\", \"fontStyle\": \"bold\"},");
                sb.append("{\"text\": \"AI융합학과\", \"x\": 575, \"y\": 290, \"fontSize\": 12, \"fill\": \"#eab308\", \"fontStyle\": \"bold\"},");

                // Bottom Row
                // Left (Center 225)
                sb.append("{\"text\": \"기업연계SW캡스톤디자인\", \"x\": 150, \"y\": 465, \"fontSize\": 11, \"fill\": \"#1e40af\", \"fontStyle\": \"bold\"},");
                // Center (Center 500)
                sb.append("{\"text\": \"모바일시스템공학프로젝트\", \"x\": 430, \"y\": 465, \"fontSize\": 11, \"fill\": \"#1e40af\", \"fontStyle\": \"bold\"},");
                sb.append("{\"text\": \"융합보안학과\", \"x\": 525, \"y\": 465, \"fontSize\": 12, \"fill\": \"#9333ea\", \"fontStyle\": \"bold\"},"); // Kept
                                                                                                                                                // this
                                                                                                                                                // one
                                                                                                                                                // as
                                                                                                                                                // it
                                                                                                                                                // was
                                                                                                                                                // in
                                                                                                                                                // the
                                                                                                                                                // middle
                // Right (Center 750)
                sb.append("{\"text\": \"XR온캠퍼스인턴십\", \"x\": 700, \"y\": 465, \"fontSize\": 11, \"fill\": \"#1e40af\", \"fontStyle\": \"bold\"}");
                // Removed Overseas and Registration labels
                sb.append("],");

                // Doors
                sb.append("\"doors\": [");
                sb.append("{\"text\": \"출입문\", \"x\": 790, \"y\": 110, \"width\": 15, \"height\": 70, \"fill\": \"#1e40af\"},");
                sb.append("{\"text\": \"출입문\", \"x\": 790, \"y\": 460, \"width\": 15, \"height\": 70, \"fill\": \"#1e40af\"}");
                sb.append("],");

                // Lines (Brackets)
                sb.append("\"lines\": [");
                // Top Row Left Bracket (Under 14-06) - Points UP to y=100
                sb.append("{\"points\": [100, 102, 100, 120, 550, 120, 550, 102], \"stroke\": \"#1e40af\", \"strokeWidth\": 2},");
                // Top Row Right Bracket (Under 05-01) - Points UP to y=100
                sb.append("{\"points\": [550, 102, 550, 120, 800, 120, 800, 102], \"stroke\": \"#1e40af\", \"strokeWidth\": 2},");

                // Left Column Bracket (Right of 15-22) - Points LEFT to x=100
                sb.append("{\"points\": [102, 100, 120, 100, 120, 500, 102, 500], \"stroke\": \"#1e40af\", \"strokeWidth\": 2},");

                // Bottom Row Left Bracket (Above 23-25) - Points DOWN to y=500
                sb.append("{\"points\": [150, 498, 150, 480, 300, 480, 300, 498], \"stroke\": \"#1e40af\", \"strokeWidth\": 2},");
                // Bottom Row Center Bracket (Above 26-33) - Points DOWN to y=500
                sb.append("{\"points\": [300, 498, 300, 480, 700, 480, 700, 498], \"stroke\": \"#1e40af\", \"strokeWidth\": 2},");
                // Bottom Row Right Bracket (Above 34-35) - Points DOWN to y=500
                sb.append("{\"points\": [700, 498, 700, 480, 800, 480, 800, 498], \"stroke\": \"#1e40af\", \"strokeWidth\": 2}");
                sb.append("]");

                sb.append("}");
                return sb.toString();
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
