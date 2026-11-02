package CS.back.global.qa.local;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.regex.Pattern;

/** Docker inspect로 수집한 독립 local QA 대상의 불변 식별자다. Strict qa-mutation 대상과 공유하지 않는다. */
public record LocalIsolatedMutationTarget(
        String targetId, String dockerContext, String engineId, String composeProject,
        String networkId, String beContainerId, String mysqlContainerId, String mysqlInstanceId,
        String mysqlDatabase, String schemaId, String beImageId) {
    public static final String TYPE = "LOCAL_ISOLATED_QA";
    public static final String ENVIRONMENT = "LOCAL_QA_ONLY";
    public static final String SCOPE = "EVENT_CREATE_IMAGELESS";
    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9._-]{2,80}");
    private static final Pattern SHA = Pattern.compile("sha256:[0-9a-f]{64}");
    private static final Pattern DOCKER_ID = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern ENGINE = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    public LocalIsolatedMutationTarget {
        if (!ID.matcher(targetId).matches() || !ID.matcher(dockerContext).matches()
                || !ENGINE.matcher(engineId).matches() || !composeProject.startsWith("local-qa-")
                || !DOCKER_ID.matcher(networkId).matches() || !DOCKER_ID.matcher(beContainerId).matches()
                || !DOCKER_ID.matcher(mysqlContainerId).matches() || !ID.matcher(mysqlInstanceId).matches()
                || !mysqlDatabase.startsWith("booster_local_qa_") || !ID.matcher(schemaId).matches()
                || !SHA.matcher(beImageId).matches()) {
            throw new IllegalArgumentException("invalid local isolated mutation target");
        }
    }

    public String canonical() {
        return String.join("|", TYPE, ENVIRONMENT, SCOPE, targetId, dockerContext, engineId,
                composeProject, networkId, beContainerId, mysqlContainerId, mysqlInstanceId,
                mysqlDatabase, schemaId, beImageId);
    }
    public String digest() {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical().getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException("target digest unavailable", e); }
    }
}
