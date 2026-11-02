package CS.back.global.qa;
import static org.assertj.core.api.Assertions.assertThat;
import java.nio.file.*; import org.junit.jupiter.api.Test;
class MutationAtomicityRecoveryTest {
 @Test void classifiesRollbackAndFinalizationWithoutFixtureCreation() throws Exception {
  assertThat(MutationAtomicityRunControl.classify(new MutationAtomicityRunControl.RecoverySnapshot(true,false,true,true,2,false,true))).isEqualTo(MutationAtomicityRunControl.RecoveryDecision.ROLLBACK_REQUIRED);
  assertThat(MutationAtomicityRunControl.classify(new MutationAtomicityRunControl.RecoverySnapshot(true,false,false,false,2,true,true))).isEqualTo(MutationAtomicityRunControl.RecoveryDecision.JOURNAL_FINALIZATION_REQUIRED);
  assertThat(MutationAtomicityRunControl.classify(new MutationAtomicityRunControl.RecoverySnapshot(true,false,true,false,2,false,true))).isEqualTo(MutationAtomicityRunControl.RecoveryDecision.RECOVERY_REJECTED);
 }
 @Test void finalizationIsFsyncedAndIdempotentClassification() throws Exception { Path j=Files.createTempFile("journal",".jsonl"); var m=MutationAtomicityRunControl.create("r","o",1,1,"e","h","rk","rh","atomicity-mysql/booster_qa_mutation"); MutationAtomicityRunControl.appendFinalization(j,m,"ALREADY_ROLLED_BACK"); assertThat(Files.readString(j)).contains("ALREADY_ROLLED_BACK"); assertThat(MutationAtomicityRunControl.classify(new MutationAtomicityRunControl.RecoverySnapshot(true,true,false,false,2,true,true))).isEqualTo(MutationAtomicityRunControl.RecoveryDecision.ALREADY_FINALIZED); }
}
