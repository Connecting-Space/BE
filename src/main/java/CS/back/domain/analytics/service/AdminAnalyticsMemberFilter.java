package CS.back.domain.analytics.service;

import java.util.List;

/** analytics 백오피스 회원 필터 — 단일 ID 또는 이름·이메일 검색 결과 */
public record AdminAnalyticsMemberFilter(boolean applyMemberIds, List<Long> memberIds) {

    public static AdminAnalyticsMemberFilter unrestricted() {
        return new AdminAnalyticsMemberFilter(false, List.of());
    }

    public static AdminAnalyticsMemberFilter noMatches() {
        return new AdminAnalyticsMemberFilter(true, List.of());
    }

    public static AdminAnalyticsMemberFilter of(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return noMatches();
        }
        return new AdminAnalyticsMemberFilter(true, ids);
    }

    public boolean hasNoMatches() {
        return applyMemberIds && (memberIds == null || memberIds.isEmpty());
    }
}
