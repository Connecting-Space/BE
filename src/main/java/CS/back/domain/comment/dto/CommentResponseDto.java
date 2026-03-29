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

    @Getter
    @AllArgsConstructor
    public static class MemberInfoDto {
        private Long id;
        private String name;
        /** 프로필 이미지(S3 URL 등). 없으면 null */
        private String profileImageUrl;
    }
}
