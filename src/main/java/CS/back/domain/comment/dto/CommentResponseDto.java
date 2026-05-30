package CS.back.domain.comment.dto;

import CS.back.domain.comment.entity.AuthorType;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class CommentResponseDto {

    private Long id;
    private Long parentId;
    private String content;

    private AuthorType authorType;
    private MemberInfoDto memberInfo;

    private List<CommentResponseDto> replies;

    @JsonProperty("mine")
    private boolean isMine;
    private boolean isDeleted;
    /** 내용이 한 번이라도 수정된 경우 */
    private boolean edited;
    /** 작성 시각(서버 로컬, ISO-8601). 프론트는 KST 기준 상대 시각으로 표시 */
    private String createdAt;
    /** 부스 댓글의 이벤트 맥락(없으면 null) */
    private Long eventId;

    @Getter
    @AllArgsConstructor
    public static class MemberInfoDto {
        private Long id;
        private String name;
        /** 프로필 이미지(S3 URL 등). 없으면 null */
        private String profileImageUrl;
    }
}
