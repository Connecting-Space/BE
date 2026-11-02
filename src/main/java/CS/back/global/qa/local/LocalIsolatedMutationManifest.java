package CS.back.global.qa.local;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Base64;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** HMAC manifest for a separately inspected LOCAL_ISOLATED_QA target. It is intentionally not accepted by Strict qa-mutation code. */
public record LocalIsolatedMutationManifest(String manifestId, String runId, String operationId,
        long organizerMemberId, LocalIsolatedMutationTarget target, long issuedAtEpochSecond, long expiresAtEpochSecond,
        String signature) {
    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9._-]{2,80}");
    public String canonical() { return String.join("|", "local-mutation-manifest/v1", LocalIsolatedMutationTarget.TYPE,
            LocalIsolatedMutationTarget.ENVIRONMENT, LocalIsolatedMutationTarget.SCOPE, manifestId, runId, operationId,
            Long.toString(organizerMemberId), target.canonical(), target.digest(), Long.toString(issuedAtEpochSecond), Long.toString(expiresAtEpochSecond)); }
    public void verifyFor(LocalIsolatedMutationTarget observed, String run, String operation, String key, Clock clock) {
        if (!ID.matcher(manifestId).matches() || !ID.matcher(runId).matches() || !ID.matcher(operationId).matches()
                || organizerMemberId <= 0 || !runId.equals(run) || !operationId.equals(operation)
                || target == null || !target.digest().equals(observed.digest()) || !target.canonical().equals(observed.canonical()) || issuedAtEpochSecond > clock.instant().getEpochSecond()
                || expiresAtEpochSecond <= clock.instant().getEpochSecond()
                || !MessageDigest.isEqual(hmac(key, canonical()).getBytes(StandardCharsets.US_ASCII), signature.getBytes(StandardCharsets.US_ASCII))) {
            throw new IllegalStateException("local isolated mutation manifest is invalid");
        }
    }
    static String hmac(String key, String value) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("local target HMAC key unavailable");
        try { Mac mac=Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8),"HmacSHA256")); return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException("local target HMAC unavailable", e); }
    }
}
