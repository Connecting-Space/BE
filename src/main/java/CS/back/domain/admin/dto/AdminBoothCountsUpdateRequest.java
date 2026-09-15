package CS.back.domain.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminBoothCountsUpdateRequest {
    private Integer viewCount;
    private Long cooldownViewCount;
    private Integer likesCount;
    private Integer commentsCount;
    private Integer visitorsCount;
}
