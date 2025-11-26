package CS.back.domain.comment.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.Instant;

@Getter
@AllArgsConstructor
public class AnonymousCommentResponseDto {
    private Long id;
    private String content;
    private String visitorId;
    private Instant createdAt;
}

