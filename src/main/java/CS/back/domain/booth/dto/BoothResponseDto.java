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
    private String ownerName;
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
            String ownerName,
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
        this.ownerName = ownerName;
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
