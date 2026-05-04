package CS.back.domain.dashboard.dto;

import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class BoothOperatorDashboardResponseDto {
    /**
     * 이벤트별 좋아요·댓글 활동(분석 로그) 및 해당 맥락의 최근 댓글 요약. eventId 가 null 인 행은
     * «이벤트 미지정» 누적(구버전 클라이언트 등)입니다.
     */
    private List<EventEngagementDto> engagementsByEvent;

    private Long boothId;
    private long uniqueViewUsers;
    private long cooldownTotalViewUsers;
    private long totalViews;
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
        private long analyticsCommentCount;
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
