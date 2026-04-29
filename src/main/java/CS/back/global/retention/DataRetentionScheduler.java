package CS.back.global.retention;

import CS.back.domain.analytics.repository.AnalyticsLogRepository;
import CS.back.domain.analytics.service.AdminAnalyticsAccessLogService;
import CS.back.domain.member.service.EmailVerificationStore;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataRetentionScheduler {

    private static final int ANALYTICS_LOG_RETENTION_MONTHS = 12;
    private static final int ADMIN_ACCESS_LOG_RETENTION_MONTHS = 12;

    private final AnalyticsLogRepository analyticsLogRepository;
    private final AdminAnalyticsAccessLogService adminAnalyticsAccessLogService;
    private final EmailVerificationStore emailVerificationStore;

    @Scheduled(cron = "0 15 3 * * *", zone = "Asia/Seoul")
    @Transactional
    public void purgeAnalyticsAndAdminAccessLogs() {
        LocalDateTime analyticsCutoff = LocalDateTime.now().minusMonths(ANALYTICS_LOG_RETENTION_MONTHS);
        int deletedAnalytics = analyticsLogRepository.deleteAllOlderThan(analyticsCutoff);

        LocalDateTime adminAccessCutoff = LocalDateTime.now().minusMonths(ADMIN_ACCESS_LOG_RETENTION_MONTHS);
        int deletedAdminAccess = adminAnalyticsAccessLogService.deleteOlderThan(adminAccessCutoff);

        log.info(
                "DataRetentionScheduler purged old logs: analytics={}, adminAccess={}, analyticsCutoff={}, adminAccessCutoff={}",
                deletedAnalytics,
                deletedAdminAccess,
                analyticsCutoff,
                adminAccessCutoff);
    }

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Seoul")
    public void purgeExpiredEmailVerificationData() {
        emailVerificationStore.purgeExpiredData();
    }
}
