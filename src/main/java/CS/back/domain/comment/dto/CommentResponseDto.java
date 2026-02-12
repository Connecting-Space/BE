package CS.back.domain.comment.dto;

import CS.back.domain.comment.entity.AuthorType;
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

    private boolean isMine;
    private boolean isDeleted;

    @Getter
    @AllArgsConstructor
    public static class MemberInfoDto {
        private Long id;
        private String name;
    }
}
