package CS.back.global.qa;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class JdbcMutationEventOwnershipRepositoryTest {

    @Test
    void bindsEveryV2AuditColumnExactlyOnceInMigrationOrder() {
        CapturingJdbcTemplate jdbc = new CapturingJdbcTemplate();
        MutationEventOwnershipRepository repository = new JdbcMutationEventOwnershipRepository(jdbc);
        Instant recordedAt = Instant.parse("2031-01-01T10:00:00Z");
        repository.insert(new MutationEventOwnershipRepository.MutationEventOwnershipRow(
                "run-1", "operation-1", 2, "EVENT_ROLE", 44L, 7L, 7L, "CREATED", "a".repeat(64),
                "{\"resourceType\":\"EVENT_ROLE\",\"eventId\":44,\"memberId\":7}", "b".repeat(64), recordedAt));

        assertThat(jdbc.sql.chars().filter(character -> character == '?').count()).isEqualTo(13);
        assertThat(jdbc.sql).contains("expected_state_hash, resource_key_json, resource_key_sha256, created_at, updated_at")
                .contains("?, cast(? as json), ?, ?, ?");
        assertThat(jdbc.arguments).hasSize(13).containsExactly(
                "run-1", "operation-1", 2, "EVENT_ROLE", 44L, 7L, 7L, "CREATED", "a".repeat(64),
                "{\"resourceType\":\"EVENT_ROLE\",\"eventId\":44,\"memberId\":7}", "b".repeat(64),
                java.sql.Timestamp.from(recordedAt), java.sql.Timestamp.from(recordedAt));
    }

    private static final class CapturingJdbcTemplate extends JdbcTemplate {
        private String sql;
        private Object[] arguments;

        @Override
        public int update(String sql, Object... args) {
            this.sql = sql;
            this.arguments = args;
            return 1;
        }
    }
}
