package CS.back.domain.admin.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ManualEventCommentRequest {
    private String writerName;
    private String writerProfileImageUrl;
    private String createdAt; // optional, supports ISO-8601 or 'yyyy-MM-dd HH:mm:ss.SSSSSS'
    private String content;
    private Boolean isAnonymous = false;
    private Long eventId; // optional
    private Integer depth = 0;
    private Long parentId;
}