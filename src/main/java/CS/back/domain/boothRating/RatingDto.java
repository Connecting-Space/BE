package CS.back.domain.boothRating;

import CS.back.global.util.ApiDateTimeFormat;

public record RatingDto(Long id, Long boothId, Long memberId, String name, String profileImageUrl,
                        int score, String comment, String createdAt) {
    static RatingDto from(BoothRating rating) {
        var author = rating.getMember();
        return new RatingDto(rating.getId(), rating.getBooth().getId(), author.getId(), author.getName(),
                author.getProfileImageUrl(), rating.getScore(), rating.getComment(),
                ApiDateTimeFormat.format(rating.getCreatedAt()));
    }
}
