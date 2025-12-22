package CS.back.domain.rating.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AnonymousRatingRequestDto {
    private String targetType; // "event" or "booth"
    private Long targetId;
    private Integer score; // 1..5
}

