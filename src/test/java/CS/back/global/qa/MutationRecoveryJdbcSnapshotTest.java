package CS.back.global.qa;
import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
class MutationRecoveryJdbcSnapshotTest { @Test void recoveryClassifierKeepsCreatedAndRolledBackSeparate(){ var a=new MutationAtomicityRunControl.RecoverySnapshot(true,false,true,true,2,false,true); var b=new MutationAtomicityRunControl.RecoverySnapshot(true,false,false,false,2,true,true); assertThat(MutationAtomicityRunControl.classify(a)).isEqualTo(MutationAtomicityRunControl.RecoveryDecision.ROLLBACK_REQUIRED); assertThat(MutationAtomicityRunControl.classify(b)).isEqualTo(MutationAtomicityRunControl.RecoveryDecision.JOURNAL_FINALIZATION_REQUIRED); } }
