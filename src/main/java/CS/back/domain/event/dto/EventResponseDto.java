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

    /** 초대 전용 이벤트 여부 */
    private Boolean inviteOnly;
}
