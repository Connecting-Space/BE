package CS.back.domain.event.dto;

import CS.back.domain.event.entity.Status;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventResponseDto {

    private Long id;

    private String title;

    private String description;

    private LocalDateTime startDate;

    private LocalDateTime endDate;

    private Status status;

    private String location;

    private String mapLayout;

    private Integer viewCount;

    /** analytics 기반 쿨다운 적용 조회 수(주최 대시보드 「총 방문자 수」와 동일 기준). 목록/상세 응답에 포함 */
    private Long cooldownViewCount;

    private Integer likesCount;

    private Integer sharesCount;

    private Integer visitorsCount;

    private Integer commentsCount;

    private String titleImage;

    private List<String> imageUrls;

    private Long hostId;
    private String hostName;
    /** 주최자(ORGANIZER) 프로필 이미지. 없으면 null */
    private String hostProfileImageUrl;

    /** 주최자 정의 부스 카테고리(라벨·색) */
    private List<EventCategoryDto> categories;

    /** 주최자 정의 수상팀 옵션(라벨·색) */
    private List<EventCategoryDto> awardTeams;

    /** 초대 전용 이벤트 여부 */
    private Boolean inviteOnly;

    /** 관리자 비공개 처리 여부. false면 일반 사용자에게 비노출 */
    private Boolean isPublic;

    /**
     * 이벤트에 연결된 부스 수 (M:N + 슬롯 배정 + 배치도 linkedBoothId 합집합).
     * {@link CS.back.domain.event.service.EventService#getBoothsByEventId(Long)}와 동일 기준.
     */
    private Integer totalBooths;
}
