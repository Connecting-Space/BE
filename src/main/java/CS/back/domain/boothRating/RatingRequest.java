package CS.back.domain.boothRating;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.databind.JsonNode;

public record RatingRequest(Long eventId, Integer score, String comment, String visitToken) {
    // Jackson otherwise accepts a fractional star rating by silently truncating it.
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    static RatingRequest fromJson(JsonNode body) {
        var event = body.path("eventId");
        var stars = body.path("score");
        var text = body.get("comment");
        if (!event.isIntegralNumber() || !event.canConvertToLong()
                || !stars.isIntegralNumber() || !stars.canConvertToInt()
                || (text != null && !text.isNull() && !text.isTextual())) {
            throw new IllegalArgumentException("행사 ID와 별점은 정수, 평가 내용은 문자열이어야 합니다.");
        }
        return new RatingRequest(event.longValue(), stars.intValue(),
                text == null ? null : text.textValue(), body.path("visitToken").textValue());
    }
}
