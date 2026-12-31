package CS.back.domain.analytics.service;

import CS.back.domain.analytics.dto.AnalyticsTrackCommand;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsDeviceType;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class AnalyticsDeadLetterStoreTest {

    @TempDir
    Path root;

    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void failedBatchCanBeReadBackWithOriginalTimestampAndRestrictedPermissions() throws Exception {
        Path directory = root.resolve("dead-letter");
        AnalyticsDeadLetterStore store = new AnalyticsDeadLetterStore(mapper, directory.toString());
        store.initialize();
        AnalyticsTrackCommand command = new AnalyticsTrackCommand(1L, 2L, null, "visitor", "V:test",
                AnalyticsActionType.BOOTH_VIEW, null, null, AnalyticsDeviceType.DESKTOP,
                LocalDateTime.of(2026, 12, 31, 0, 0));
        Path file = store.store(List.of(command), new IllegalArgumentException("invalid"), 1);

        var saved = mapper.readValue(file.toFile(), AnalyticsDeadLetterStore.FailedBatch.class);
        assertEquals(List.of(command), saved.commands());
        assertEquals(1, saved.attempts());
        assertEquals(IllegalArgumentException.class.getName(), saved.failureType());
        assertNotNull(saved.failedAt());
        assertEquals(PosixFilePermissions.fromString("rw-------"), Files.getPosixFilePermissions(file));
        assertEquals(PosixFilePermissions.fromString("rwx------"), Files.getPosixFilePermissions(directory));
        try (var files = Files.list(directory)) {
            assertEquals(List.of(file), files.toList());
        }
    }

    @Test
    void unavailableStorageIsReportedRatherThanAcknowledged() throws Exception {
        Path directory = root.resolve("removed");
        AnalyticsDeadLetterStore store = new AnalyticsDeadLetterStore(mapper, directory.toString());
        store.initialize();
        Files.delete(directory);
        assertThrows(UncheckedIOException.class,
                () -> store.store(List.of(), new IllegalStateException("failed"), 3));
    }

    @Test
    void invalidStorageDirectoryFailsInitialization() throws Exception {
        Path file = Files.createFile(root.resolve("file"));
        AnalyticsDeadLetterStore store = new AnalyticsDeadLetterStore(mapper, file.toString());
        assertThrows(UncheckedIOException.class, store::initialize);
    }
}
