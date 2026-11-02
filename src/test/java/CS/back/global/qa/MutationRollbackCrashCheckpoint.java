package CS.back.global.qa;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

/** Test-only crash rendezvous. Never self-terminates; an external orchestrator owns SIGKILL. */
interface MutationRollbackCrashCheckpoint {
    enum Point { PRE_TRANSACTION, AFTER_EVENT_ROLE_DELETE, AFTER_DB_COMMIT_BEFORE_JOURNAL }
    void reached(Point point, String runId, String operationId, Path journal);

    static MutationRollbackCrashCheckpoint noop() { return (point, run, operation, journal) -> { }; }

    static MutationRollbackCrashCheckpoint fromEnvironment() {
        String configured = System.getenv("ATOMICITY_CRASH_CHECKPOINT");
        String directory = System.getenv("ATOMICITY_CRASH_MARKER_DIRECTORY");
        if (configured == null || configured.isBlank() || directory == null || directory.isBlank()) return noop();
        return new FileMarkerHook(Point.valueOf(configured), Path.of(directory));
    }

    final class FileMarkerHook implements MutationRollbackCrashCheckpoint {
        private final Point enabled; private final Path directory;
        FileMarkerHook(Point enabled, Path directory) { this.enabled = enabled; this.directory = directory; }
        @Override public void reached(Point point, String runId, String operationId, Path journal) {
            if (point != enabled) return;
            try {
                publish(directory, point, runId, operationId, journal);
                waitForExternalTermination();
            } catch (IOException failure) { throw new IllegalStateException("crash checkpoint marker publication failed", failure); }
        }
        static Path publish(Path directory, Point point, String runId, String operationId, Path journal) throws IOException {
                Files.createDirectories(directory);
                Path temporary = directory.resolve("." + runId + "-" + operationId + ".tmp");
                Path marker = directory.resolve(runId + "-" + operationId + "-" + point + ".json");
                String payload = "{\"runId\":\"" + runId + "\",\"operationId\":\"" + operationId + "\",\"checkpoint\":\"" + point + "\",\"pid\":\"" + ProcessHandle.current().pid() + "\",\"timestamp\":\"" + Instant.now() + "\",\"journal\":\"" + journal.getFileName() + "\"}";
                try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) { channel.write(ByteBuffer.wrap(payload.getBytes(StandardCharsets.UTF_8))); channel.force(true); }
                try { Files.move(temporary, marker, StandardCopyOption.ATOMIC_MOVE); }
                catch (AtomicMoveNotSupportedException unsupported) { Files.move(temporary, marker); }
                // Directory fsync is platform-dependent; marker-file force above is mandatory evidence.
                return marker;
        }
        private void waitForExternalTermination() {
            try { new java.util.concurrent.CountDownLatch(1).await(); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); throw new IllegalStateException("crash checkpoint wait interrupted", interrupted); }
        }
    }
}
