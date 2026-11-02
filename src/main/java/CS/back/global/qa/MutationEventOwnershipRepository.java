package CS.back.global.qa;

import java.time.Instant;

/**
 * Mutation 전용 테이블의 좁은 JDBC 경계다. JPA entity로 만들지 않아 Desktop QA
 * schema exporter가 이 QA-only audit table을 일반 schema에 포함하지 않는다.
 */
public interface MutationEventOwnershipRepository {
    void claim(MutationEventRunContext context);
    void insert(MutationEventOwnershipRow row);

    record MutationEventOwnershipRow(
            String runId,
            String operationId,
            int operationSequence,
            String resourceType,
            long eventId,
            Long roleMemberId,
            long ownerMemberId,
            String ownershipStatus,
            String expectedStateHash,
            String resourceKeyJson,
            String resourceKeySha256,
            Instant recordedAt) { }
}
