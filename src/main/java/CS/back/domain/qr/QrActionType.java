package CS.back.domain.qr;

/** Likes and comments are reserved and cannot be submitted by clients. Only saved ratings qualify. */
public enum QrActionType {
    BOOTH_VIEW, EXTERNAL_LINK_CLICK, SHARE, BOOTH_LIKE, COMMENT, RATING;

    boolean isFeedback() {
        return this == BOOTH_LIKE || this == COMMENT || this == RATING;
    }
}
