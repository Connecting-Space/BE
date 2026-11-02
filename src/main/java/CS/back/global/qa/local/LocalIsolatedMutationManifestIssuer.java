package CS.back.global.qa.local;

import java.time.Clock;
import java.util.UUID;

/** Non-HTTP issuer API. A caller must bring an explicit local approval receipt and an inspect-derived target. */
public final class LocalIsolatedMutationManifestIssuer {
    private LocalIsolatedMutationManifestIssuer() { }
    public static LocalIsolatedMutationManifest issue(LocalMutationApprovalReceipt approval,
            LocalIsolatedMutationTarget target, String runId, String operationId, long organizerMemberId,
            String targetSpecificHmacKey, Clock clock, long ttlSeconds) {
        if (ttlSeconds <= 0 || ttlSeconds > 300 || organizerMemberId <= 0) throw new IllegalArgumentException("invalid local manifest issuance input");
        approval.requireFor(target, runId, operationId, clock);
        long now=clock.instant().getEpochSecond();
        LocalIsolatedMutationManifest unsigned=new LocalIsolatedMutationManifest("local-manifest-"+UUID.randomUUID(), runId,
                operationId, organizerMemberId, target, now, now+ttlSeconds, "");
        return new LocalIsolatedMutationManifest(unsigned.manifestId(), unsigned.runId(), unsigned.operationId(),
                unsigned.organizerMemberId(), unsigned.target(), unsigned.issuedAtEpochSecond(), unsigned.expiresAtEpochSecond(),
                LocalIsolatedMutationManifest.hmac(targetSpecificHmacKey, unsigned.canonical()));
    }
}
