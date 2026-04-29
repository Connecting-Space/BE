package CS.back.domain.analytics.repository;

import CS.back.domain.analytics.entity.AdminAnalyticsAccessLog;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminAnalyticsAccessLogRepository extends JpaRepository<AdminAnalyticsAccessLog, Long> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from AdminAnalyticsAccessLog l where l.createdAt < :cutoff")
    int deleteAllOlderThan(@Param("cutoff") LocalDateTime cutoff);
}
