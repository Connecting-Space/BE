package CS.back.domain.dashboard.dto;

import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class BoothOperatorDashboardResponseDto {
    /**
     * 이벤트별 좋아요·댓글(booth_like·comment 의 event_id 맥락) 및 해당 맥락의 최근 댓글 요약.
     * eventId 가 null 인 행은 «이벤트 미지정» 누적(구 데이터·맥락 없이 작성된 활동)입니다.
     */
    private List<EventEngagementDto> engagementsByEvent;

    private Long boothId;
    private long uniqueViewUsers;
    private long cooldownTotalViewUsers;
    private long totalViews;
    /** booth_like + 부스 댓글(삭제 제외). 링크·이미지·공유 클릭 미포함 */
    private long totalInteractions;
    private long imageClickOrExpandCount;
    private long externalLinkClickCount;
    private List<LinkClickMetricDto> linkClickMetrics;
    /** 최근 7일, 일 단위 */
    private List<DashboardTrendPointDto> dailyViewTrend;
    /** 최근 30일, 일 단위 */
    private List<DashboardTrendPointDto> dailyViewTrend30;
    /** 최근 4주, 주 단위(월요일 시작) */
    private List<DashboardTrendPointDto> weeklyViewTrend;
    private List<DashboardTrendPointDto> dailyInteractionTrend;
    private List<DashboardTrendPointDto> dailyInteractionTrend30;
    private List<DashboardTrendPointDto> weeklyInteractionTrend;

    /** 직전 동일 길이 기간 대비 증가율(%). null = 비교 불가(이전·현재 모두 0 등) */
    private Double viewTrendChangePct7d;
    private Double interactionTrendChangePct7d;
    private Double viewTrendChangePct30d;
    private Double interactionTrendChangePct30d;
    private Double viewTrendChangePct4w;
    private Double interactionTrendChangePct4w;

    /** 선택 기간 방문 세션 수(상단 「총 방문자 수」와 동일 30분 규칙) */
    private long sessionVisitors7d;
    private long sessionVisitors30d;
    private long sessionVisitors4w;
    /** 선택 기간 고유 방문자(actorKey distinct, BOOTH_VIEW) */
    private long uniqueVisitors7d;
    private long uniqueVisitors30d;
    private long uniqueVisitors4w;

    @Getter
    @Builder
    public static class LinkClickMetricDto {
        private String targetKey;
        private long value;
    }

    @Getter
    @Builder
    public static class EventEngagementDto {
        private Long eventId;
        private String eventTitle;
        private long likeCount;
        /** 삭제되지 않은 부스 댓글(루트·답글 포함), eventId 맥락별 */
        private long commentCount;
        private List<RecentCommentSnippetDto> recentComments;
    }

    @Getter
    @Builder
    public static class RecentCommentSnippetDto {
        private Long id;
        private String content;
        private String authorDisplayName;
        private boolean edited;
        private String createdAt;
    }

}
