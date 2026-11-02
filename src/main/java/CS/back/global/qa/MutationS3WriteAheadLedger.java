package CS.back.global.qa;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * qa-mutation 업로드 전용 Write-Ahead Ledger다. 프로덕션 프로필에서는 Bean이 생성되지 않는다.
 * Run ID는 호출 인자가 아니라 검증된 Manifest에서만 읽는다.
 */
@Component
@Profile("qa-mutation")
public class MutationS3WriteAheadLedger {
    public static final String LEDGER_SCHEMA = "mutation-s3-write-ahead/1";
    public static final String APPROVED_DIRECTORY = "/var/lib/booster-qa-mutation/s3-ledger";
    public static final String MANIFEST_DIRECTORY = "/var/lib/booster-qa-mutation/s3-ledger-manifest";
    static final String ENGINE_ID = "358756e5-d0b6-4e79-9c90-599b3a10f223";
    static final String COMPOSE_PROJECT = "booster-qa-mutation";
    static final String DATABASE = "booster_qa_mutation";
    static final String BUCKET = "booster-qa-mutation";
    static final String PREFIX = "qa-mutation/";
    /** SDK 모델 필드가 아니라 request override header로 조건부 생성을 요청한다. 서버의 원자성은 별도 런타임 증거가 필요하다. */
    public static final String CONDITIONAL_CREATE = "request-override-if-none-match";
    private static final Pattern RUN_ID = Pattern.compile("[a-z0-9][a-z0-9._-]{2,80}");

    private final Path directory;
    private final MutationRunManifest manifest;
    private final boolean approvedDirectoryOnly;
    private boolean failNextWrite;
    private boolean failNextFsync;
    private boolean failNextOutcome;

    @Autowired
    public MutationS3WriteAheadLedger(
            @Value("${qa-mutation.ledger.directory:}") String directory,
            @Value("${qa-mutation.ledger.run-manifest:}") String manifestPath) {
        this(Path.of(directory.isBlank() ? APPROVED_DIRECTORY : directory), readManifest(manifestPath), true);
    }

    MutationS3WriteAheadLedger(Path directory, MutationRunManifest manifest) {
        this(directory, manifest, false);
    }

    private MutationS3WriteAheadLedger(Path directory, MutationRunManifest manifest, boolean approvedDirectoryOnly) {
        this.directory = directory;
        this.manifest = manifest;
        this.approvedDirectoryOnly = approvedDirectoryOnly;
    }

    public CompletableFuture<software.amazon.awssdk.services.s3.model.PutObjectResponse> putAfterDurableRecord(
            String bucket,
            String objectKey,
            Supplier<CompletableFuture<software.amazon.awssdk.services.s3.model.PutObjectResponse>> put) {
        reserveBeforePut(bucket, objectKey);
        CompletableFuture<software.amazon.awssdk.services.s3.model.PutObjectResponse> uploaded = put.get();
        return uploaded.handle((response, error) -> {
            UploadState state = error == null && response != null && response.sdkHttpResponse().isSuccessful()
                    ? UploadState.PUT_CONFIRMED
                    : isPreconditionConflict(error) ? UploadState.PUT_CONFLICT
                    : isConcurrencyConflict(error) || isTimeout(error) ? UploadState.PUT_UNCERTAIN : UploadState.PUT_FAILED;
            try {
                recordOutcome(bucket, objectKey, state);
            } catch (RuntimeException updateFailure) {
                if (error != null) updateFailure.addSuppressed(error);
                throw updateFailure;
            }
            if (error != null) throw new IllegalStateException(error);
            if (state != UploadState.PUT_CONFIRMED) throw new IllegalStateException("S3 PUT was not confirmed");
            return response;
        });
    }

    public Path reserveBeforePut(String bucket, String objectKey) {
        return reserveBeforePut(bucket, objectKey, manifest == null ? "" : manifest.runId(), null, Instant.now());
    }

    public Path reserveBeforePut(String bucket, String objectKey, String requestedRunId, Boolean knownObjectExists, Instant createdAt) {
        if (approvedDirectoryOnly && !Path.of(APPROVED_DIRECTORY).equals(directory)) throw rejected("ledger directory is not the approved Mutation volume path");
        if (manifest == null || !manifest.approved()) throw rejected("trusted mutation run manifest is unavailable");
        if (!manifest.matchesApprovedTarget()) throw rejected("run manifest does not match the approved Mutation engine, database, or bucket");
        if (!manifest.conditionalCreateVerified()) throw rejected("S3 conditional create is not verified for this mutation run");
        if (requestedRunId == null || !requestedRunId.equals(manifest.runId())) throw rejected("untrusted run id");
        if (!RUN_ID.matcher(manifest.runId()).matches() || isProtectedRun(manifest.runId())) throw rejected("run id is not an approved mutation run");
        if (!BUCKET.equals(bucket)) throw rejected("unexpected bucket");
        if (!isExactObjectKey(objectKey)) throw rejected("object key is outside the mutation event or booth namespace");
        if (Boolean.TRUE.equals(knownObjectExists)) throw rejected("existing object cannot be recorded as CREATED");
        String operationId = operationId(manifest.runId(), objectKey);
        Path runDirectory = runDirectory(manifest.runId());
        String document = document(manifest, operationId, objectKey, createdAt, UploadState.PENDING_PUT);
        withLock(runDirectory, () -> {
            if (failNextWrite) throw rejected("ledger write failed");
            rejectConflictingRecord(runDirectory, operationId, objectKey);
            durableWrite(runDirectory.resolve(operationId + ".json"), document.getBytes(StandardCharsets.UTF_8));
        });
        return runDirectory.resolve(operationId + ".json");
    }

    public void recordOutcome(String bucket, String objectKey, UploadState state) {
        if (state == UploadState.DB_COMMIT_CONFIRMED) throw rejected("database commit is not observed at the S3 boundary");
        String operationId = operationId(manifest.runId(), objectKey);
        Path pending = runDirectory(manifest.runId()).resolve(operationId + ".json");
        if (!Files.isRegularFile(pending)) throw rejected("pending ledger record is missing");
        readRequired(pending);
        if (failNextOutcome) throw rejected("ledger outcome update failed");
        String outcome = outcomeDocument(operationId, bucket, objectKey, state);
        withLock(runDirectory(manifest.runId()), () -> durableWrite(runDirectory(manifest.runId()).resolve(operationId + ".outcome.json"), outcome.getBytes(StandardCharsets.UTF_8)));
    }

    public UploadState currentState(String objectKey) {
        String operationId = operationId(manifest.runId(), objectKey);
        Path pending = runDirectory(manifest.runId()).resolve(operationId + ".json");
        readRequired(pending);
        Path outcome = runDirectory(manifest.runId()).resolve(operationId + ".outcome.json");
        if (!Files.exists(outcome)) return UploadState.PENDING_PUT;
        return UploadState.valueOf(readOutcomeState(outcome));
    }

    public String readOutcomeState(Path file) {
        try {
            String text = Files.readString(file);
            String state = field(text, "uploadState");
            if (!field(text, "contentSha256").equals(sha256(textWithHash(text, "")))) throw rejected("outcome checksum mismatch");
            return state;
        } catch (IOException exception) {
            throw rejected("outcome record is unreadable");
        }
    }

    public StoredLedger readRequired(Path file) {
        try {
            String text = Files.readString(file);
            StoredLedger stored = StoredLedger.parse(text);
            if (!stored.contentSha256().equals(sha256(textWithHash(text, "")))) throw rejected("ledger checksum mismatch");
            return stored;
        } catch (IOException exception) {
            throw rejected("ledger record is unreadable");
        }
    }

    public static boolean isExactObjectKey(String resourceId) {
        if (resourceId == null || !resourceId.startsWith(PREFIX) || resourceId.endsWith("/") || resourceId.contains("*") || resourceId.contains("..") || resourceId.contains("//")) return false;
        String logical = resourceId.substring(PREFIX.length());
        return logical.startsWith("event_images/") || logical.startsWith("booth_images/");
    }

    public static String operationId(String runId, String objectKey) {
        return "s3-" + sha256(runId + "\n" + objectKey).substring(0, 32);
    }

    void failNextWrite() { this.failNextWrite = true; }
    void failNextFsync() { this.failNextFsync = true; }
    void failNextOutcome() { this.failNextOutcome = true; }

    private void rejectConflictingRecord(Path runDirectory, String operationId, String objectKey) throws IOException {
        if (!Files.isDirectory(runDirectory)) return;
        try (var files = Files.list(runDirectory)) {
            for (Path file : files.filter(path -> path.getFileName().toString().endsWith(".json") && !path.getFileName().toString().endsWith(".outcome.json")).sorted().toList()) {
                StoredLedger stored = readRequired(file);
                if (stored.operationId().equals(operationId) || stored.resourceId().equals(objectKey)) throw rejected("object key or operation id is already reserved");
                if (!stored.runId().equals(manifest.runId())) throw rejected("ledger record belongs to another run");
                if ("baseline".equals(stored.ownerScope()) || "BASELINE".equals(stored.action()) || "UNKNOWN".equals(stored.action())) throw rejected("baseline or unknown ownership is protected");
            }
        }
        Path runs = directory.resolve("runs");
        if (!Files.isDirectory(runs)) return;
        try (var siblings = Files.list(runs)) {
            for (Path sibling : siblings.filter(Files::isDirectory).sorted().toList()) {
                if (sibling.getFileName().toString().equals(manifest.runId())) continue;
                try (var files = Files.list(sibling)) {
                    for (Path file : files.filter(path -> path.getFileName().toString().endsWith(".json") && !path.getFileName().toString().endsWith(".outcome.json")).toList()) {
                        StoredLedger stored = readRequired(file);
                        if (stored.resourceId().equals(objectKey)) throw rejected("object key belongs to another run");
                    }
                }
            }
        }
    }

    private void durableWrite(Path target, byte[] bytes) throws IOException {
        Files.createDirectories(target.getParent());
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp-" + java.util.UUID.randomUUID());
        try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            channel.write(ByteBuffer.wrap(bytes));
            fsync(channel);
        } catch (IOException exception) {
            Files.deleteIfExists(temporary);
            throw exception;
        }
        if (Files.exists(target)) {
            Files.deleteIfExists(temporary);
            throw new FileAlreadyExistsException(target.toString());
        }
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            Files.deleteIfExists(temporary);
            throw exception;
        }
        fsyncDirectory(target.getParent());
    }

    private void withLock(Path runDirectory, IoAction action) {
        try {
            rejectSymlink(directory);
            rejectSymlink(directory.resolve("runs"));
            Files.createDirectories(runDirectory);
            rejectSymlink(runDirectory);
            Path root = directory.toRealPath();
            Path realRun = runDirectory.toRealPath();
            if (!realRun.startsWith(root)) throw rejected("ledger path escapes through a symlink");
            Path lockPath = runDirectory.resolve(".ledger.lock");
            try (FileChannel channel = FileChannel.open(lockPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE); var ignored = channel.lock()) {
                action.run();
            }
        } catch (MutationLedgerRejectedException exception) {
            throw exception;
        } catch (IOException exception) {
            throw rejected(exception.getMessage() == null ? "ledger io failed" : exception.getMessage());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw rejected("ledger lock interrupted");
        }
    }

    protected void fsync(FileChannel channel) throws IOException {
        if (failNextFsync) throw new IOException("fsync failed");
        channel.force(true);
    }

    protected void fsyncDirectory(Path directory) throws IOException {
        if (failNextFsync) throw new IOException("fsync failed");
        try (FileChannel channel = FileChannel.open(directory, StandardOpenOption.READ)) {
            channel.force(true);
        } catch (IOException primary) {
            if (primary instanceof java.nio.file.FileSystemException == false && (primary.getMessage() == null || !primary.getMessage().toLowerCase().contains("directory"))) throw primary;
            Process process = new ProcessBuilder("python3", "-c", "import os,sys; fd=os.open(sys.argv[1], os.O_DIRECTORY | os.O_RDONLY); os.fsync(fd); os.close(fd)", directory.toString()).start();
            int code;
            try { code = process.waitFor(); }
            catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new IOException("directory fsync interrupted", exception); }
            if (code != 0) throw new IOException("directory fsync failed");
        }
    }

    private Path runDirectory(String runId) {
        Path resolved = directory.resolve("runs").resolve(runId).normalize();
        if (!resolved.startsWith(directory.resolve("runs").normalize())) throw rejected("run path escapes the ledger directory");
        return resolved;
    }

    private static void rejectSymlink(Path path) {
        if (path != null && Files.isSymbolicLink(path)) throw rejected("ledger symlink is rejected");
    }

    private static MutationRunManifest readManifest(String manifestPath) {
        if (manifestPath == null || manifestPath.isBlank()) return null;
        if (manifestPath.contains("/secrets/") || manifestPath.contains("\\secrets\\")) return null;
        Path manifest = Path.of(manifestPath).normalize();
        if (manifest.startsWith(Path.of(APPROVED_DIRECTORY))) return null;
        try {
            if (!Files.isRegularFile(Path.of(manifestPath))) return null;
            return MutationRunManifest.parse(Files.readString(Path.of(manifestPath)));
        } catch (IOException | RuntimeException exception) {
            return null;
        }
    }

    private static boolean isTimeout(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof java.util.concurrent.TimeoutException || (current.getMessage() != null && current.getMessage().toLowerCase().contains("timed out"))) return true;
            current = current.getCause();
        }
        return false;
    }

    private static boolean isPreconditionConflict(Throwable error) { return s3Status(error, 412); }

    private static boolean isConcurrencyConflict(Throwable error) { return s3Status(error, 409); }

    private static boolean s3Status(Throwable error, int expectedStatus) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof software.amazon.awssdk.services.s3.model.S3Exception s3 && s3.statusCode() == expectedStatus) return true;
            current = current.getCause();
        }
        return false;
    }

    private static boolean isProtectedRun(String runId) {
        return "baseline".equals(runId) || "unknown".equals(runId);
    }

    private static String document(MutationRunManifest manifest, String operationId, String objectKey, Instant createdAt, UploadState state) {
        String unsigned = "{"
                + "\"schemaVersion\":1,"
                + "\"ledgerSchema\":\"" + LEDGER_SCHEMA + "\","
                + "\"runId\":\"" + manifest.runId() + "\","
                + "\"operationId\":\"" + operationId + "\","
                + "\"storageType\":\"s3\","
                + "\"resourceType\":\"s3-object\","
                + "\"bucket\":\"" + BUCKET + "\","
                + "\"resourceId\":\"" + objectKey + "\","
                + "\"ownerScope\":\"scenario\","
                + "\"action\":\"CREATED\","
                + "\"beforeStateReference\":null,"
                + "\"afterStateReference\":null,"
                + "\"dependencyIds\":[],"
                + "\"createdAt\":\"" + createdAt + "\","
                + "\"rollbackStatus\":\"planned\","
                + "\"validationStatus\":\"valid\","
                + "\"uploadState\":\"" + state.name() + "\","
                + "\"engineId\":\"" + ENGINE_ID + "\","
                + "\"composeProject\":\"" + COMPOSE_PROJECT + "\","
                + "\"mysqlDatabase\":\"" + DATABASE + "\","
                + "\"contentSha256\":\"\""
                + "}";
        return unsigned.substring(0, unsigned.length() - 2) + sha256(unsigned) + "\"}";
    }

    private static String outcomeDocument(String operationId, String bucket, String objectKey, UploadState state) {
        String unsigned = "{\"schemaVersion\":1,\"operationId\":\"" + operationId + "\",\"bucket\":\"" + bucket + "\",\"resourceId\":\"" + objectKey + "\",\"uploadState\":\"" + state.name() + "\",\"contentSha256\":\"\"}";
        return unsigned.substring(0, unsigned.length() - 2) + sha256(unsigned) + "\"}";
    }

    private static String textWithHash(String text, String hash) {
        return text.replaceFirst("\"contentSha256\":\"[0-9a-f]*\"", "\"contentSha256\":\"" + hash + "\"");
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static MutationLedgerRejectedException rejected(String reason) {
        return new MutationLedgerRejectedException(reason);
    }

    @FunctionalInterface
    private interface IoAction { void run() throws IOException, InterruptedException; }

    static final class MutationLedgerRejectedException extends IllegalStateException {
        MutationLedgerRejectedException(String reason) { super(reason); }
    }

    public enum UploadState { PENDING_PUT, PUT_CONFIRMED, PUT_CONFLICT, PUT_FAILED, PUT_UNCERTAIN, DB_COMMIT_CONFIRMED, RECOVERY_REQUIRED }

    public record MutationRunManifest(boolean approved, String runId, String engineId, String composeProject, String mysqlDatabase, String s3Bucket, String s3Prefix, boolean conditionalCreateVerified) {
        MutationRunManifest(boolean approved, String runId, String engineId, String composeProject, String mysqlDatabase, String s3Bucket, String s3Prefix) {
            this(approved, runId, engineId, composeProject, mysqlDatabase, s3Bucket, s3Prefix, false);
        }

        public boolean matchesApprovedTarget() {
            return approved && ENGINE_ID.equals(engineId) && COMPOSE_PROJECT.equals(composeProject) && DATABASE.equals(mysqlDatabase) && BUCKET.equals(s3Bucket) && PREFIX.equals(s3Prefix) && RUN_ID.matcher(runId == null ? "" : runId).matches() && !isProtectedRun(runId);
        }

        static MutationRunManifest parse(String json) {
            return new MutationRunManifest(
                    json.contains("\"approved\":true"),
                    field(json, "runId"),
                    field(json, "engineId"),
                    field(json, "composeProject"),
                    field(json, "mysqlDatabase"),
                    field(json, "s3Bucket"),
                    field(json, "s3Prefix"),
                    json.contains("\"conditionalCreateVerified\":true"));
        }
    }

    public record StoredLedger(String runId, String operationId, String storageType, String resourceType, String bucket, String resourceId, String ownerScope, String action, String uploadState, String contentSha256) {
        static StoredLedger parse(String json) {
            if (json == null || !json.startsWith("{") || !json.endsWith("}")) throw rejected("ledger record is corrupt");
            StoredLedger stored = new StoredLedger(field(json, "runId"), field(json, "operationId"), field(json, "storageType"), field(json, "resourceType"), field(json, "bucket"), field(json, "resourceId"), field(json, "ownerScope"), field(json, "action"), field(json, "uploadState"), field(json, "contentSha256"));
            if (!"s3".equals(stored.storageType()) || !"s3-object".equals(stored.resourceType()) || !"CREATED".equals(stored.action()) || !isExactObjectKey(stored.resourceId())) throw rejected("ledger record does not match the s3 object contract");
            return stored;
        }
    }

    private static String field(String json, String name) {
        String marker = "\"" + name + "\":\"";
        int start = json.indexOf(marker);
        if (start < 0) throw rejected("ledger field is missing: " + name);
        int from = start + marker.length();
        int end = json.indexOf('"', from);
        if (end < 0) throw rejected("ledger field is corrupt: " + name);
        return json.substring(from, end);
    }
}
