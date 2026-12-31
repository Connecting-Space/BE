package CS.back.domain.analytics.service;

import CS.back.domain.analytics.dto.AnalyticsTrackCommand;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 실패 배치의 명령·원래 접수 시각을 보존한다. 자동 재실행은 하지 않는다. */
@Component
public class AnalyticsDeadLetterStore {

    private final ObjectMapper objectMapper;
    private final Path directory;

    public AnalyticsDeadLetterStore(
            ObjectMapper objectMapper,
            @Value("${analytics.track.dead-letter-directory:var/analytics/dead-letter}")
                    String directory) {
        this.objectMapper = objectMapper;
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void initialize() {
        try {
            Files.createDirectories(directory,
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
            if (!Files.isWritable(directory)) {
                throw new IOException("Analytics dead-letter directory is not writable");
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot initialize analytics dead-letter storage", ex);
        }
    }

    public Path store(List<AnalyticsTrackCommand> commands, RuntimeException failure, int attempts) {
        Path temporary = null;
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(new FailedBatch(
                    LocalDateTime.now(ZoneOffset.UTC), failure.getClass().getName(),
                    attempts, List.copyOf(commands)));
            temporary = Files.createTempFile(directory, "batch-", ".pending",
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }
            Path destination = temporary.resolveSibling(
                    temporary.getFileName().toString().replace(".pending", ".json"));
            Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE);
            try (FileChannel channel = FileChannel.open(directory, StandardOpenOption.READ)) {
                channel.force(true);
            }
            return destination;
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot persist analytics dead-letter batch", ex);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // 완성되지 않은 .pending 파일은 재처리 대상으로 사용하지 않는다.
                }
            }
        }
    }

    public record FailedBatch(
            LocalDateTime failedAt, String failureType, int attempts,
            List<AnalyticsTrackCommand> commands) {}
}
