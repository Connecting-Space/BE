package CS.back.global.qa.local;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.time.*;
import org.junit.jupiter.api.Test;

class LocalIsolatedMutationTargetContractTest {
    private static final Clock CLOCK=Clock.fixed(Instant.parse("2026-10-26T00:00:00Z"),ZoneOffset.UTC);
    private static final String KEY="target-specific-hmac-key-not-shared-with-strict";
    @Test void localTargetBindsEveryObservedIdentityAndRequiresExplicitReceipt() {
        LocalIsolatedMutationTarget target=target("358756e5-d0b6-4e79-9c90-599b3a10f223", "local-qa-auth", hex('a'), hex('b'), hex('c'), "mysql-r9b", "booster_local_qa_r9b", "schema-v4");
        LocalMutationApprovalReceipt approval=new LocalMutationApprovalReceipt("approval-r9b-001","run-r9b-001","op-r9b-001",target.digest(),LocalIsolatedMutationTarget.SCOPE,CLOCK.instant().plusSeconds(120).getEpochSecond(),true);
        LocalIsolatedMutationManifest manifest=LocalIsolatedMutationManifestIssuer.issue(approval,target,"run-r9b-001","op-r9b-001",1,KEY,CLOCK,60);
        manifest.verifyFor(target,"run-r9b-001","op-r9b-001",KEY,CLOCK);
        reject(()->manifest.verifyFor(target("358756e5-d0b6-4e79-9c90-599b3a10f224","local-qa-auth",hex('a'),hex('b'),hex('c'),"mysql-r9b","booster_local_qa_r9b","schema-v4"),"run-r9b-001","op-r9b-001",KEY,CLOCK));
        reject(()->manifest.verifyFor(target("358756e5-d0b6-4e79-9c90-599b3a10f223","local-qa-other",hex('a'),hex('b'),hex('c'),"mysql-r9b","booster_local_qa_r9b","schema-v4"),"run-r9b-001","op-r9b-001",KEY,CLOCK));
        reject(()->manifest.verifyFor(target("358756e5-d0b6-4e79-9c90-599b3a10f223","local-qa-auth",hex('d'),hex('b'),hex('c'),"mysql-r9b","booster_local_qa_r9b","schema-v4"),"run-r9b-001","op-r9b-001",KEY,CLOCK));
        reject(()->manifest.verifyFor(target("358756e5-d0b6-4e79-9c90-599b3a10f223","local-qa-auth",hex('a'),hex('b'),hex('c'),"mysql-r9b","booster_local_qa_other","schema-v4"),"run-r9b-001","op-r9b-001",KEY,CLOCK));
        reject(()->manifest.verifyFor(target("358756e5-d0b6-4e79-9c90-599b3a10f223","local-qa-auth",hex('a'),hex('b'),hex('d'),"mysql-r9b","booster_local_qa_r9b","schema-v4"),"run-r9b-001","op-r9b-001",KEY,CLOCK));
        reject(()->manifest.verifyFor(target,"run-r9b-002","op-r9b-001",KEY,CLOCK));
        reject(()->manifest.verifyFor(target,"run-r9b-001","op-r9b-002",KEY,CLOCK));
        reject(()->manifest.verifyFor(target,"run-r9b-001","op-r9b-001","wrong-key",CLOCK));
        reject(()->manifest.verifyFor(target,"run-r9b-001","op-r9b-001",KEY,Clock.offset(CLOCK,Duration.ofSeconds(61))));
        LocalMutationApprovalReceipt absent=new LocalMutationApprovalReceipt("approval-r9b-002","run-r9b-002","op-r9b-002",target.digest(),LocalIsolatedMutationTarget.SCOPE,CLOCK.instant().plusSeconds(120).getEpochSecond(),false);
        reject(()->LocalIsolatedMutationManifestIssuer.issue(absent,target,"run-r9b-002","op-r9b-002",1,KEY,CLOCK,60));
    }
    private static LocalIsolatedMutationTarget target(String engine,String project,String network,String be,String mysql,String instance,String db,String schema){return new LocalIsolatedMutationTarget("target-r9b-auth", "colima-booster-qa-mutation",engine,project,network,be,mysql,instance,db,schema,"sha256:"+hex('e'));}
    private static String hex(char c){return String.valueOf(c).repeat(64);}
    private static void reject(Runnable r){assertThatThrownBy(r::run).isInstanceOf(IllegalStateException.class);}
}
