package CS.back.domain.analytics.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.test.context.ContextConfiguration;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false", "spring.sql.init.mode=never"})
@ContextConfiguration(classes = AnalyticsLogOccurrencePersistenceTest.JpaConfig.class)
class AnalyticsLogOccurrencePersistenceTest {

    private static final LocalDateTime AUDIT_TIME = LocalDateTime.of(2027, 1, 1, 0, 0);

    @Autowired
    TestEntityManager entities;

    @Test
    void jpaAuditingDoesNotOverwriteOccurrenceTimeAndReloadedLogsKeepSessionBoundaries() {
        LocalDateTime firstTime = AUDIT_TIME.minusDays(1);
        AnalyticsLog first = log(firstTime);
        AnalyticsLog duplicate = log(firstTime.plusSeconds(10));
        AnalyticsLog later = log(firstTime.plusMinutes(30).plusSeconds(5));
        entities.persistAndFlush(first);
        entities.persistAndFlush(duplicate);
        entities.persistAndFlush(later);
        entities.clear();
        List<AnalyticsLog> reloaded = List.of(entities.find(AnalyticsLog.class, first.getId()),
                entities.find(AnalyticsLog.class, duplicate.getId()),
                entities.find(AnalyticsLog.class, later.getId()));
        assertEquals(firstTime, reloaded.getFirst().getCreatedAt());
        assertEquals(AUDIT_TIME, reloaded.getFirst().getUpdatedAt());
        assertEquals(firstTime.plusMinutes(30).plusSeconds(5), reloaded.get(2).getCreatedAt());
        AnalyticsSessionAggregator aggregator = new AnalyticsSessionAggregator();
        assertEquals(2, aggregator.dedupeViewRequestBursts(reloaded).size());
        assertEquals(2, aggregator.countVisitorSessions(reloaded));
    }

    @Test
    void synchronousLogsStillReceiveDefaultAuditTimestamp() {
        AnalyticsLog log = log(null);
        entities.persistAndFlush(log);
        assertEquals(AUDIT_TIME, log.getCreatedAt());
        assertEquals(AUDIT_TIME, log.getUpdatedAt());
    }

    private AnalyticsLog log(LocalDateTime occurredAt) {
        AnalyticsLog log = new AnalyticsLog();
        log.setEventId(1L);
        log.setBoothId(1L);
        log.setActorKey("V:test");
        log.setActionType(AnalyticsActionType.BOOTH_VIEW);
        if (occurredAt != null) {
            log.recordOccurrence(occurredAt);
        }
        return log;
    }

    @Configuration
    @AutoConfigurationPackage(basePackageClasses = AnalyticsLog.class)
    @EntityScan(basePackageClasses = AnalyticsLog.class)
    @EnableJpaAuditing(dateTimeProviderRef = "auditTime")
    static class JpaConfig {
        @Bean
        DateTimeProvider auditTime() {
            return () -> Optional.of(AUDIT_TIME);
        }
    }
}
