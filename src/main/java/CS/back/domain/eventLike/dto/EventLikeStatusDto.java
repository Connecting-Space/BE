package CS.back.domain.eventLike.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EventLikeStatusDto {

    @JsonProperty("liked")
    private boolean liked;

    private long likeCount;
}
