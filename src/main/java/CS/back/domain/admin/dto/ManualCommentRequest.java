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
    private Long memberId;
    private Boolean isAnonymous = false;
    private String content;
    private String createdAt; // ISO-8601 string, optional
    private Long eventId; // optional
    private Integer depth = 0; // default root
    private Long parentId; // optional
}
