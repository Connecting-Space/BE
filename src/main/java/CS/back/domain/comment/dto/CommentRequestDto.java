package CS.back.domain.comment.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = false)
public class CommentRequestDto {
    private String targetType; // "event", "booth", or "board"
    private Long targetId;
    private String content;
    private Long parentId; // optional, 대댓글일 경우 부모 comment id
    /** 부스 댓글일 때 선택: 분석 event_id에 사용. 해당 이벤트에 부스가 연결되어 있어야 함 */
    private Long eventId;
}
