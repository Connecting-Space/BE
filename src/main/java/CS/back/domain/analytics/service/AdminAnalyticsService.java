package CS.back.domain.analytics.service;

import CS.back.domain.analytics.dto.AdminAnalyticsHourlyTrendResponseDto;
import CS.back.domain.analytics.dto.AdminAnalyticsLogPageResponseDto;
import CS.back.domain.analytics.dto.AdminAnalyticsOverviewResponseDto;
import CS.back.domain.analytics.entity.AnalyticsActionType;

public interface AdminAnalyticsService {
    AdminAnalyticsLogPageResponseDto getLogs(
            Long eventId,
            Long boothId,
            AnalyticsActionType actionType,
            Long memberFilterId,
            String memberName,
            String memberEmail,
            String visitorUuid,
            String actorKey,
            String clientIp,
            int page,
            int size);

    AdminAnalyticsOverviewResponseDto getOverview(
            Long eventId,
            Long boothId,
            AnalyticsActionType actionType,
            Long memberFilterId,
            String memberName,
            String memberEmail,
            String visitorUuid,
            String actorKey,
            String clientIp);

    AdminAnalyticsHourlyTrendResponseDto getHourlyTrendForDate(
            Long eventId,
            Long boothId,
            AnalyticsActionType actionType,
            Long memberFilterId,
            String memberName,
            String memberEmail,
            String visitorUuid,
            String actorKey,
            String clientIp,
            java.time.LocalDate date);
}
