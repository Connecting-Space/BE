package CS.back.domain.admin.dto;

import lombok.Getter;
import lombok.Setter;
import javax.validation.constraints.NotNull;

@Getter
@Setter
public class ManualEventCommentRequest {
    @NotNull
    private String writerName;
    @NotNull
    private String writerProfileImageUrl;
    @NotNull
    private String createdAt;
    @NotNull
    private String content;
}