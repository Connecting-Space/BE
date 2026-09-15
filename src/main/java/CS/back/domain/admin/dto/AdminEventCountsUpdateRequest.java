package CS.back.domain.admin.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminEventCountsUpdateRequest {
    private Integer viewCount;
    private Long cooldownViewCount;
    private Integer likesCount;
    private Integer commentsCount;
    private Integer visitorsCount;
}