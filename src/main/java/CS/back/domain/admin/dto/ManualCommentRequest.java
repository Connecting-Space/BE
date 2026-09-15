package CS.back.domain.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ManualCommentRequest {
    /** ignored: member will be set to admin performing the request */
    private Long memberId;
    private Boolean isAnonymous = false;
    private String content;
    /** Flexible timestamp formats accepted (ISO-8601 or "yyyy-MM-dd HH:mm:ss.SSSSSS") */
    private String createdAt; // optional
    private Long eventId; // optional
    private Integer depth = 0; // default root
    private Long parentId; // optional

    /** Optional override for displayed author name/profile when creating a manual comment */
    private String writerName;
    private String writerProfileImageUrl;
}
