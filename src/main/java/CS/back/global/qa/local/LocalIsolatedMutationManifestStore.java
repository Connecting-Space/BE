package CS.back.global.qa.local;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;

/** Read-only consumer for an issuer-published local manifest. Publishing stays outside the BE. */
public final class LocalIsolatedMutationManifestStore {
    private LocalIsolatedMutationManifestStore() { }

    public static LocalIsolatedMutationManifest read(Path path, String key, LocalIsolatedMutationTarget observed, Clock clock) {
        try {
            if (key == null || key.isBlank() || !Files.isRegularFile(path) || Files.isSymbolicLink(path)) {
                throw new IllegalStateException("local isolated mutation manifest is unavailable");
            }
            String json = Files.readString(path, StandardCharsets.UTF_8);
            LocalIsolatedMutationTarget target = new LocalIsolatedMutationTarget(
                    field(json, "targetId"), field(json, "dockerContext"), field(json, "engineId"), field(json, "composeProject"),
                    field(json, "networkId"), field(json, "beContainerId"), field(json, "mysqlContainerId"), field(json, "mysqlInstanceId"),
                    field(json, "mysqlDatabase"), field(json, "schemaId"), field(json, "beImageId"));
            LocalIsolatedMutationManifest result = new LocalIsolatedMutationManifest(
                    field(json, "manifestId"), field(json, "runId"), field(json, "operationId"), Long.parseLong(field(json, "organizerMemberId")), target,
                    Long.parseLong(field(json, "issuedAtEpochSecond")), Long.parseLong(field(json, "expiresAtEpochSecond")), field(json, "signature"));
            result.verifyFor(observed, result.runId(), result.operationId(), key, clock);
            return result;
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("local isolated mutation manifest has invalid numeric fields", exception);
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("local isolated mutation manifest is unreadable", exception);
        }
    }

    private static String field(String json, String name) {
        String needle = "\"" + name + "\":\"";
        int start = json.indexOf(needle);
        if (start >= 0) {
            int valueStart = start + needle.length();
            int end = json.indexOf('"', valueStart);
            if (end > valueStart) return json.substring(valueStart, end);
        }
        needle = "\"" + name + "\":";
        start = json.indexOf(needle);
        if (start >= 0) {
            int valueStart = start + needle.length();
            int end = valueStart;
            while (end < json.length() && Character.isDigit(json.charAt(end))) end++;
            if (end > valueStart) return json.substring(valueStart, end);
        }
        throw new IllegalStateException("local isolated mutation manifest field is missing: " + name);
    }
}
