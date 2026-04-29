package CS.back.domain.analytics.service;

import CS.back.domain.analytics.entity.AdminAnalyticsAccessLog;
import CS.back.domain.analytics.repository.AdminAnalyticsAccessLogRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminAnalyticsAccessLogService {

    private final AdminAnalyticsAccessLogRepository adminAnalyticsAccessLogRepository;

    @Transactional
    public void logAccess(Long adminMemberId, String querySummary) {
        if (adminMemberId == null) {
            return;
        }
        AdminAnalyticsAccessLog log = new AdminAnalyticsAccessLog();
        log.setAdminMemberId(adminMemberId);
        log.setQuerySummary(querySummary);
        adminAnalyticsAccessLogRepository.save(log);
    }

    @Transactional
    public int deleteOlderThan(LocalDateTime cutoff) {
        return adminAnalyticsAccessLogRepository.deleteAllOlderThan(cutoff);
    }
}
