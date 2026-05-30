package CS.back.domain.analytics.entity;

public enum AnalyticsActionType {
    EVENT_VIEW,
    BOOTH_VIEW,
    BOARD_VIEW,
    BOOTH_LIKE,
    EVENT_LIKE,
    COMMENT,
    EXTERNAL_LINK_CLICK,

    /** Primary Owner 부스 클레임(초대 링크) */
    BOOTH_CLAIM,
    /** Co-Owner 초대 수락 */
    BOOTH_CO_OWNER_ADDED,
    BOOTH_UPDATE,
    BOOTH_DELETE,
    MEMBER_LOGIN,
    MEMBER_LOGOUT,
    MEMBER_SIGNUP,

    /** @deprecated 신규 기록 없음 — 과거 로그 조회용 */
    @Deprecated
    SHARE,
    /** @deprecated 신규 기록 없음 */
    @Deprecated
    BOOTH_CLICK,
    /** @deprecated 신규 기록 없음 */
    @Deprecated
    IMAGE_CLICK
}
