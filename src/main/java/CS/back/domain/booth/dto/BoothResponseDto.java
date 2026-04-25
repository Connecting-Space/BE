package CS.back.domain.booth.dto;

import CS.back.domain.event.dto.EventSummaryDto;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
@AllArgsConstructor
public class BoothResponseDto {

    private Long id;
    /** 부스 소유자(Member) ID — 클라이언트에서 수정 권한 판별에 사용 */
    private Long ownerId;
    private String ownerName;
    /** 부스 소유자 프로필 이미지. 없으면 null */
    private String ownerProfileImageUrl;
    private String name;
    private String title;
    private String link;
    private String description;
    private Integer viewCount;
    private Integer likesCount;
    private Integer visitorsCount;
    private Integer commentsCount;
    private String titleImage;
    private List<String> imageUrls;
    private List<LinkDto> links;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String category;
    private Set<EventSummaryDto> events;

    public BoothResponseDto(
            Long id,
            Long ownerId,
            String ownerName,
            String ownerProfileImageUrl,
            String name,
            String title,
            String description,
            Integer viewCount,
            Integer likesCount,
            Integer visitorsCount,
            Integer commentsCount,
            String titleImage,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            String category
    ) {
        this.id = id;
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.ownerProfileImageUrl = ownerProfileImageUrl;
        this.name = name;
        this.title = title;
        this.description = description;
        this.viewCount = viewCount;
        this.likesCount = likesCount;
        this.visitorsCount = visitorsCount;
        this.commentsCount = commentsCount;
        this.titleImage = titleImage;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.category = category;
        this.events = null; // 또는 Set.of()
    }
}
