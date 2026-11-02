package CS.back.global.qa;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * JdbcTemplate은 현재 Spring transaction의 DataSource-bound Connection을 사용한다.
 * 이 repository는 별도 propagation을 선언하지 않으며 caller의 transaction 밖에서는
 * MutationEventOwnershipService가 먼저 fail-closed 한다.
 */
@Repository
class JdbcMutationEventOwnershipRepository implements MutationEventOwnershipRepository {
    private final JdbcTemplate jdbcTemplate;

    JdbcMutationEventOwnershipRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void claim(MutationEventRunContext context) {
        int affected = jdbcTemplate.update("""
                insert into mutation_event_approval_consumption
                (manifest_id, run_id, operation_id, organizer_member_id, consumed_at)
                values (?, ?, ?, ?, current_timestamp(6))
                """, context.manifestId(), context.runId(), context.operationId(), context.organizerMemberId());
        if (affected != 1) throw new IllegalStateException("Mutation event run manifest was already consumed");
    }

    @Override
    public void insert(MutationEventOwnershipRow row) {
        int affected = jdbcTemplate.update("""
                insert into mutation_run_ownership
                (run_id, operation_id, operation_sequence, resource_type, event_id, role_member_id,
                 owner_member_id, ownership_status, expected_state_hash, resource_key_json, resource_key_sha256, created_at, updated_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, cast(? as json), ?, ?, ?)
                """,
                row.runId(), row.operationId(), row.operationSequence(), row.resourceType(), row.eventId(),
                row.roleMemberId(), row.ownerMemberId(), row.ownershipStatus(), row.expectedStateHash(),
                row.resourceKeyJson(), row.resourceKeySha256(), java.sql.Timestamp.from(row.recordedAt()), java.sql.Timestamp.from(row.recordedAt()));
        if (affected != 1) throw new IllegalStateException("mutation ownership insert did not affect exactly one row");
    }
}
