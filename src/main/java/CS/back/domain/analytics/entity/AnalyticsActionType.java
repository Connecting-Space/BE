package CS.back.domain.analytics.entity;

public enum AnalyticsActionType {
    EVENT_VIEW,
    BOOTH_VIEW,
    BOARD_VIEW,
    BOOTH_LIKE,
    EVENT_LIKE,
    COMMENT,
    EXTERNAL_LINK_CLICK,
    /** 부스·이벤트 공유 버튼(네이티브 공유·링크 복사) */
    SHARE,

    /** Primary Owner 부스 클레임(초대 링크) */
    BOOTH_CLAIM,
    /** Co-Owner 초대 수락 */
    BOOTH_CO_OWNER_ADDED,
    BOOTH_UPDATE,
    BOOTH_DELETE,
    MEMBER_LOGIN,
    MEMBER_LOGOUT,
    MEMBER_SIGNUP,

    /** @deprecated 신규 기록 없음 */
    @Deprecated
    BOOTH_CLICK,
    /** @deprecated 신규 기록 없음 */
    @Deprecated
    IMAGE_CLICK
}
