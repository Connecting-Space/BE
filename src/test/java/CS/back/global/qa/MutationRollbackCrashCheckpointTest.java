package CS.back.global.qa;
import static org.assertj.core.api.Assertions.assertThat;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
class MutationRollbackCrashCheckpointTest {
 @Test void noopDoesNothing() throws Exception {
  Path d=Files.createTempDirectory("checkpoint-noop");
  MutationRollbackCrashCheckpoint.noop().reached(MutationRollbackCrashCheckpoint.Point.PRE_TRANSACTION,"r","o",d.resolve("j"));
  assertThat(Files.list(d).toList()).isEmpty();
 }
 @Test void markerIsPublishedWithCheckpointMetadata() throws Exception {
  Path d=Files.createTempDirectory("checkpoint-marker");
  Path marker=MutationRollbackCrashCheckpoint.FileMarkerHook.publish(d,MutationRollbackCrashCheckpoint.Point.AFTER_EVENT_ROLE_DELETE,"run","operation",Path.of("/journal/rollback.jsonl"));
  assertThat(Files.readString(marker)).contains("AFTER_EVENT_ROLE_DELETE").contains("\"runId\":\"run\"").contains("rollback.jsonl");
 }
}
