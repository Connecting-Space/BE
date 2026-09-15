package CS.back.domain.admin.dto;

import lombok.Getter;
import lombok.Setter;
import javax.validation.constraints.NotNull;

@Getter
@Setter
public class AdminEventCountsUpdateRequest {
    @NotNull
    private Integer likesCount;
    @NotNull
    private Integer commentsCount;
    @NotNull
    private Integer viewsCount;
}