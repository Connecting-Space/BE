package CS.back.global.qa;
import static org.assertj.core.api.Assertions.*;
import java.nio.file.*; import java.util.Map; import org.junit.jupiter.api.Test;
class MutationAtomicityRunControlTest {
 @Test void modesAndManifestRoundTrip() throws Exception { assertThat(MutationAtomicityRunControl.Mode.from("SEED")).isEqualTo(MutationAtomicityRunControl.Mode.SEED); assertThatThrownBy(()->MutationAtomicityRunControl.Mode.from("x")).isInstanceOf(IllegalStateException.class); Path p=Files.createTempDirectory("seed").resolve("m.json"); var m=MutationAtomicityRunControl.create("r","o",1,1,"e","h","rk","rh","atomicity-mysql/booster_qa_mutation"); MutationAtomicityRunControl.writeNew(p,m); assertThat(MutationAtomicityRunControl.read(p).runId()).isEqualTo("r"); assertThatThrownBy(()->MutationAtomicityRunControl.writeNew(p,m)).isInstanceOf(IllegalStateException.class); }
 @Test void crashRequiresCheckpointInputs(){ assertThatThrownBy(()->MutationAtomicityRunControl.requireCrashEnvironment(Map.of())).isInstanceOf(IllegalStateException.class); assertThatThrownBy(()->MutationAtomicityRunControl.requireCrashEnvironment(Map.of("ATOMICITY_CRASH_CHECKPOINT","BAD","ATOMICITY_CRASH_MARKER_DIRECTORY","/tmp"))).isInstanceOf(IllegalArgumentException.class); }
}
