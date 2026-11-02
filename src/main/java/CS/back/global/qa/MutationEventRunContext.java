package CS.back.global.qa;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Base64;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** HMAC로 서명된 qa-mutation 전용, image-less Event 단일 실행 승인이다. */
public record MutationEventRunContext(boolean approved, String manifestId, String runId, String operationId,
        String engineId, String composeProject, String mysqlDatabase, long organizerMemberId,
        String allowedOperation, boolean imagesAllowed, boolean judgingEnabled, long issuedAtEpochSecond,
        long expiresAtEpochSecond, String signature) {
    /** 기존 Test-only fixture 호환용 생성자이며 파일 검증 경로에서는 사용되지 않는다. */
    MutationEventRunContext(boolean approved, String runId, String operationId, String engineId, String composeProject, String mysqlDatabase, long organizerMemberId, String allowedOperation, boolean imagesAllowed, boolean judgingEnabled) {
        this(approved, "legacy-test-manifest", runId, operationId, engineId, composeProject, mysqlDatabase, organizerMemberId, allowedOperation, imagesAllowed, judgingEnabled, 0L, Long.MAX_VALUE, "");
    }
    static final String OPERATION = "IMAGELESS_EVENT_CREATE";
    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9._-]{2,80}");

    static MutationEventRunContext read(Path path, String signingKey, Clock clock) {
        try {
            if (signingKey == null || signingKey.isBlank()) throw new IllegalStateException("Mutation manifest verification key is unavailable");
            if (!Files.isRegularFile(path) || Files.isSymbolicLink(path)) throw new IllegalStateException("approved Mutation event run manifest is unavailable");
            String json = Files.readString(path, StandardCharsets.UTF_8);
            MutationEventRunContext result = new MutationEventRunContext(json.contains("\"approved\":true"), field(json,"manifestId"), field(json,"runId"), field(json,"operationId"), field(json,"engineId"), field(json,"composeProject"), field(json,"mysqlDatabase"), Long.parseLong(field(json,"organizerMemberId")), field(json,"allowedOperation"), json.contains("\"imagesAllowed\":true"), json.contains("\"judgingEnabled\":true"), Long.parseLong(field(json,"issuedAtEpochSecond")), Long.parseLong(field(json,"expiresAtEpochSecond")), field(json,"signature"));
            if (!MessageDigest.isEqual(hmac(signingKey, result.canonical()).getBytes(StandardCharsets.US_ASCII), result.signature.getBytes(StandardCharsets.US_ASCII))) throw new IllegalStateException("Mutation event run manifest signature is invalid");
            if (result.issuedAtEpochSecond > clock.instant().getEpochSecond() || result.expiresAtEpochSecond <= clock.instant().getEpochSecond()) throw new IllegalStateException("Mutation event run manifest is expired or not yet valid");
            return result;
        } catch (NumberFormatException e) { throw new IllegalStateException("Mutation event run manifest has invalid numeric fields", e); }
        catch (java.io.IOException e) { throw new IllegalStateException("approved Mutation event run manifest is unreadable", e); }
    }
    boolean matchesApprovedTarget() { return approved && ID.matcher(manifestId).matches() && ID.matcher(runId).matches() && ID.matcher(operationId).matches() && MutationEventOwnershipService.ENGINE_ID.equals(engineId) && MutationEventOwnershipService.COMPOSE_PROJECT.equals(composeProject) && MutationEventOwnershipService.DATABASE.equals(mysqlDatabase) && organizerMemberId == 1L && OPERATION.equals(allowedOperation) && !imagesAllowed && !judgingEnabled; }
    String canonical() { return manifestId+"|"+runId+"|"+operationId+"|"+engineId+"|"+composeProject+"|"+mysqlDatabase+"|"+organizerMemberId+"|"+allowedOperation+"|"+imagesAllowed+"|"+judgingEnabled+"|"+issuedAtEpochSecond+"|"+expiresAtEpochSecond; }
    static String hmac(String key, String value) { try { Mac mac=Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8),"HmacSHA256")); return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8))); } catch(Exception e) { throw new IllegalStateException("Mutation manifest HMAC unavailable",e); } }
    private static String field(String json,String name) { String q="\""+name+"\":\""; int p=json.indexOf(q); if(p>=0){int s=p+q.length(),e=json.indexOf('"',s);if(e>=0)return json.substring(s,e);} String n="\""+name+"\":"; p=json.indexOf(n);if(p>=0){int s=p+n.length(),e=s;while(e<json.length()&&Character.isDigit(json.charAt(e)))e++;if(e>s)return json.substring(s,e);} throw new IllegalStateException("Mutation event run manifest field is missing: "+name); }
}
