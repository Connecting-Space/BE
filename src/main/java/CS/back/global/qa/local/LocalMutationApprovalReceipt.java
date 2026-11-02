package CS.back.global.qa.local;

import java.time.Clock;
import java.util.regex.Pattern;

/** Local QA의 명시적 사용자 승인 receipt. 독립 Human Authority 증명은 아니며 issuer가 자동 생성하지 않는다. */
public record LocalMutationApprovalReceipt(String approvalId, String runId, String operationId,
        String targetDigest, String scope, long expiresAtEpochSecond, boolean explicitlyApproved) {
    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9._-]{2,80}");
    public void requireFor(LocalIsolatedMutationTarget target, String run, String operation, Clock clock) {
        if (!explicitlyApproved || !ID.matcher(approvalId).matches() || !runId.equals(run) || !operationId.equals(operation)
                || !LocalIsolatedMutationTarget.SCOPE.equals(scope) || !target.digest().equals(targetDigest)
                || expiresAtEpochSecond <= clock.instant().getEpochSecond()) {
            throw new IllegalStateException("local QA mutation approval is missing, expired, or mismatched");
        }
    }
}
