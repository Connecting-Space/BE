package CS.back.global.qa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import CS.back.domain.event.entity.*;
import CS.back.domain.member.entity.*;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

class MutationEventOwnershipServiceTest {
    private static final String KEY="unit-test-manifest-key";
    private static final Clock CLOCK=Clock.systemUTC();
    @AfterEach void clear(){TransactionSynchronizationManager.clear();}
    @Test void normalProfileDoesNotRequireManifest(){assertThat(new MutationEventOwnershipService(new MockEnvironment().withProperty("spring.profiles.active","dev"),new Capturing(),"/missing",KEY).requireApprovedImagelessEventRun(1,List.of())).isNull();}
    @Test void signedManifestIsClaimedOnceAndImageIsRejected() {
        Capturing repo=new Capturing(); MutationEventOwnershipService service=service(repo,manifest(valid()));
        begin(); MutationEventRunContext c=service.requireApprovedImagelessEventRun(1,List.of()); assertThat(repo.claims).isEqualTo(1);
        assertThatThrownBy(()->service.requireApprovedImagelessEventRun(1,List.of())).hasMessageContaining("already consumed");
        MultipartFile image=org.mockito.Mockito.mock(MultipartFile.class); assertThatThrownBy(()->service.requireApprovedImagelessEventRun(1,List.of(image))).hasMessageContaining("forbids");
    }
    @Test void tamperedOrExpiredManifestFailsClosed(){
        MutationEventRunContext m=valid(); String json=MutationEventApprovalIssuer.json(m).replace("run-event-001","run-event-002");
        assertThatThrownBy(()->service(new Capturing(),write(json)).requireApprovedImagelessEventRun(1,List.of())).hasMessageContaining("signature");
        MutationEventRunContext expired=MutationEventApprovalIssuer.issue("run-event-001","op-event-001",1,KEY,Clock.fixed(Instant.parse("2026-10-23T00:00:00Z"),ZoneOffset.UTC),1);
        assertThatThrownBy(()->service(new Capturing(),manifest(expired)).requireApprovedImagelessEventRun(1,List.of())).hasMessageContaining("expired");
    }
    @Test void issuerIsUnavailableOutsideQaMutationAndNeverOverwritesManifest(@TempDir Path directory) throws Exception {
        MockEnvironment dev = new MockEnvironment(); dev.setActiveProfiles("dev");
        assertThatThrownBy(() -> MutationEventApprovalIssuer.issueForQaMutation(dev, "run-event-001", "op-event-001", 1, KEY, CLOCK, 60)).hasMessageContaining("outside qa-mutation");
        MockEnvironment qaMutation = new MockEnvironment(); qaMutation.setActiveProfiles("qa-mutation");
        MutationEventRunContext issued = MutationEventApprovalIssuer.issueForQaMutation(qaMutation, "run-event-001", "op-event-001", 1, KEY, CLOCK, 60);
        Path target = directory.resolve("approved.json");
        MutationEventApprovalIssuer.PublicationResult result = MutationEventApprovalIssuer.writeNew(target, issued);
        assertThat(MutationEventRunContext.read(target, KEY, CLOCK).manifestId()).isEqualTo(issued.manifestId());
        assertThat(Files.getPosixFilePermissions(target)).containsExactlyInAnyOrder(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
        assertThat(result.directoryFsync()).isIn(true, false);
        assertThatThrownBy(() -> MutationEventApprovalIssuer.writeNew(target, issued)).hasMessageContaining("already exists");
    }
    @Test void concurrentConsumptionAllowsExactlyOneClaim(){
        Capturing repo = new Capturing(); MutationEventOwnershipService service = service(repo, manifest(valid()));
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            List<Future<Boolean>> results = workers.invokeAll(List.of(() -> claim(service), () -> claim(service)));
            assertThat(results.stream().filter(result -> get(result)).count()).isEqualTo(1);
            assertThat(repo.claims).isEqualTo(2);
        } catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new AssertionError(exception); }
        finally { workers.shutdownNow(); }
    }
    @Test void recordsTwoRowsAfterClaimInSameTransaction(){ Capturing r=new Capturing(); MutationEventOwnershipService s=service(r,manifest(valid())); begin(); MutationEventRunContext c=s.requireApprovedImagelessEventRun(1,List.of()); Event e=event(44); s.recordCreatedEventAndOrganizer(c,e,new EventRole(new EventRoleId(1L,44L),member(),e,EventRoleType.ORGANIZER)); assertThat(r.rows).hasSize(2); }
    private static void begin(){TransactionSynchronizationManager.initSynchronization();TransactionSynchronizationManager.setActualTransactionActive(true);}
    private static MutationEventOwnershipService service(Capturing r,String p){MockEnvironment e=new MockEnvironment();e.setActiveProfiles("qa-mutation");return new MutationEventOwnershipService(e,r,p,KEY);}
    private static MutationEventRunContext valid(){return MutationEventApprovalIssuer.issue("run-event-001","op-event-001",1,KEY,CLOCK,60);}
    private static boolean claim(MutationEventOwnershipService service) {
        begin(); try { service.requireApprovedImagelessEventRun(1, List.of()); return true; }
        catch (IllegalStateException expected) { return false; }
        finally { TransactionSynchronizationManager.clear(); }
    }
    private static boolean get(Future<Boolean> future) { try { return future.get(); } catch (Exception exception) { throw new AssertionError(exception); } }
    private static String manifest(MutationEventRunContext m){return write(MutationEventApprovalIssuer.json(m));}
    private static String write(String v){try{Path p=Files.createTempFile("mutation-manifest",".json");Files.writeString(p,v);return p.toString();}catch(Exception e){throw new IllegalStateException(e);}}
    private static Event event(long id){Event e=Event.builder().title("x").description("x").startDate(LocalDateTime.now()).endDate(LocalDateTime.now().plusHours(1)).location("x").status(Status.UPCOMING).build();org.springframework.test.util.ReflectionTestUtils.setField(e,"id",id);return e;}
    private static Member member(){Member m=Member.createMember("x@y.z","x","x","x",Gender.OTHER,"2000",null);org.springframework.test.util.ReflectionTestUtils.setField(m,"id",1L);return m;}
    static final class Capturing implements MutationEventOwnershipRepository {int claims;List<MutationEventOwnershipRow> rows=new ArrayList<>();public synchronized void claim(MutationEventRunContext c){if(++claims>1)throw new IllegalStateException("Mutation event run manifest was already consumed");}public void insert(MutationEventOwnershipRow r){rows.add(r);}}
}
