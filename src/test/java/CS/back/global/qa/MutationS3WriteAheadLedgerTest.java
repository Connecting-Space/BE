package CS.back.global.qa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import CS.back.global.S3.S3StoragePolicy;
import CS.back.global.S3.service.S3AsyncService;
import CS.back.global.qa.MutationS3WriteAheadLedger.MutationRunManifest;
import CS.back.global.qa.MutationS3WriteAheadLedger.UploadState;
import com.sun.net.httpserver.HttpServer;
import java.lang.reflect.Constructor;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.core.async.AsyncRequestBody;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.SdkHttpResponse;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

class MutationS3WriteAheadLedgerTest {
    private static final String EVENT_KEY = "qa-mutation/event_images/m-1/1000_abc123abc123_poster.png";
    private static final String BOOTH_KEY = "qa-mutation/booth_images/m-1/2000_def456def456_logo.png";
    private static final Instant FIXED = Instant.parse("2026-10-23T00:00:00Z");

    @TempDir Path directory;

    @Test void finalKeyIsPrefixedOnceAndMatchesTheSharedFixture() throws Exception {
        S3StoragePolicy policy = new S3StoragePolicy(false, "", "", true, "http://s3mock:9090/booster-qa-mutation", "qa-mutation");
        String logical = "event_images/m-1/1000_abc123abc123_poster.png";
        assertEquals(EVENT_KEY, policy.uploadKey(logical));
        assertEquals(EVENT_KEY, policy.uploadKey(policy.uploadKey(logical)));
        MutationS3WriteAheadLedger ledger = ledger("scenario-run");
        Path written = ledger.reserveBeforePut("booster-qa-mutation", EVENT_KEY, "scenario-run", null, FIXED);
        String fixture = Files.readString(Path.of("..", "..", "ai-qa", "browser-agent", "qa-e2e", "mutation", "s3-write-ahead-ledger.fixture.json")).trim();
        assertEquals(fixture, Files.readString(written));
        assertEquals(UploadState.PENDING_PUT, ledger.currentState(EVENT_KEY));
    }

    @Test void eventAndBoothUploadsGetIndependentRecordsBeforePut() {
        MutationS3WriteAheadLedger ledger = ledger("scenario-run");
        AtomicInteger puts = new AtomicInteger();
        ledger.putAfterDurableRecord("booster-qa-mutation", EVENT_KEY, () -> countedPut(puts, ledger, EVENT_KEY));
        ledger.putAfterDurableRecord("booster-qa-mutation", BOOTH_KEY, () -> countedPut(puts, ledger, BOOTH_KEY));
        assertEquals(2, puts.get());
        assertFalse(MutationS3WriteAheadLedger.operationId("scenario-run", EVENT_KEY).equals(MutationS3WriteAheadLedger.operationId("scenario-run", BOOTH_KEY)));
        assertEquals(UploadState.PUT_CONFIRMED, ledger.currentState(EVENT_KEY));
        assertEquals(UploadState.PUT_CONFIRMED, ledger.currentState(BOOTH_KEY));
    }

    @Test void ledgerWriteOrFsyncFailurePerformsNoPut() {
        MutationS3WriteAheadLedger write = ledger("scenario-run");
        write.failNextWrite();
        AtomicInteger puts = new AtomicInteger();
        assertThrows(IllegalStateException.class, () -> write.reserveBeforePut("booster-qa-mutation", EVENT_KEY, "scenario-run", null, FIXED));
        MutationS3WriteAheadLedger sync = ledger("scenario-run");
        sync.failNextFsync();
        assertThrows(IllegalStateException.class, () -> sync.putAfterDurableRecord("booster-qa-mutation", EVENT_KEY, () -> countedPut(puts, sync, EVENT_KEY)));
        assertEquals(0, puts.get());
    }

    @Test void untrustedRunWrongManifestAndForeignOrExistingObjectAreRejected() throws Exception {
        MutationS3WriteAheadLedger ledger = ledger("scenario-run");
        assertThrows(IllegalStateException.class, () -> ledger.reserveBeforePut("booster-qa-mutation", EVENT_KEY, "arbitrary-run", null, FIXED));
        assertThrows(IllegalStateException.class, () -> new MutationS3WriteAheadLedger(directory, new MutationRunManifest(false, "scenario-run", MutationS3WriteAheadLedger.ENGINE_ID, MutationS3WriteAheadLedger.COMPOSE_PROJECT, MutationS3WriteAheadLedger.DATABASE, MutationS3WriteAheadLedger.BUCKET, MutationS3WriteAheadLedger.PREFIX)).reserveBeforePut("booster-qa-mutation", EVENT_KEY));
        assertThrows(IllegalStateException.class, () -> new MutationS3WriteAheadLedger(directory, new MutationRunManifest(true, "scenario-run", "desktop-engine", MutationS3WriteAheadLedger.COMPOSE_PROJECT, MutationS3WriteAheadLedger.DATABASE, MutationS3WriteAheadLedger.BUCKET, MutationS3WriteAheadLedger.PREFIX)).reserveBeforePut("booster-qa-mutation", EVENT_KEY));
        ledger.reserveBeforePut("booster-qa-mutation", EVENT_KEY, "scenario-run", null, FIXED);
        assertThrows(IllegalStateException.class, () -> ledger.reserveBeforePut("booster-qa-mutation", EVENT_KEY, "scenario-run", null, FIXED));
        MutationS3WriteAheadLedger other = new MutationS3WriteAheadLedger(directory, manifest("other-run"));
        assertThrows(IllegalStateException.class, () -> other.reserveBeforePut("booster-qa-mutation", EVENT_KEY, "other-run", null, FIXED));
        assertThrows(IllegalStateException.class, () -> ledger.reserveBeforePut("booster-qa-mutation", "qa-mutation/booth_images/m-1/existing.png", "scenario-run", true, FIXED));
        assertThrows(IllegalStateException.class, () -> ledger.reserveBeforePut("booster-qa-mutation", "qa-mutation/qa-mutation/event_images/a.png", "scenario-run", null, FIXED));
        assertEquals(1, Files.list(directory.resolve("runs").resolve("scenario-run")).filter(path -> path.getFileName().toString().endsWith(".json") && !path.getFileName().toString().endsWith(".outcome.json")).count());
    }

    @Test void putTimeoutOutcomeFailureAndReopenKeepTheExactPendingKey() throws Exception {
        MutationS3WriteAheadLedger ledger = ledger("scenario-run");
        assertThrows(Exception.class, () -> ledger.putAfterDurableRecord("booster-qa-mutation", EVENT_KEY, () -> CompletableFuture.failedFuture(new TimeoutException("timed out"))).join());
        assertEquals(UploadState.PUT_UNCERTAIN, ledger.currentState(EVENT_KEY));
        MutationS3WriteAheadLedger confirmed = ledger("scenario-run");
        confirmed.failNextOutcome();
        AtomicInteger puts = new AtomicInteger();
        assertThrows(Exception.class, () -> confirmed.putAfterDurableRecord("booster-qa-mutation", BOOTH_KEY, () -> countedPut(puts, confirmed, BOOTH_KEY)).join());
        assertEquals(1, puts.get());
        assertEquals(UploadState.PENDING_PUT, new MutationS3WriteAheadLedger(directory, manifest("scenario-run")).currentState(BOOTH_KEY));
        assertThrows(IllegalStateException.class, () -> confirmed.recordOutcome("booster-qa-mutation", BOOTH_KEY, UploadState.DB_COMMIT_CONFIRMED));
        Path pending = directory.resolve("runs").resolve("scenario-run").resolve(MutationS3WriteAheadLedger.operationId("scenario-run", EVENT_KEY) + ".json");
        byte[] original = Files.readAllBytes(pending);
        original[20] = (byte) (original[20] ^ 1);
        Files.write(pending, original);
        assertThrows(IllegalStateException.class, () -> ledger.readRequired(pending));
    }

    @Test void springUsesTheManifestConstructorInsteadOfADefaultConstructor() throws Exception {
        Constructor<?>[] constructors = MutationS3WriteAheadLedger.class.getDeclaredConstructors();
        assertEquals(3, constructors.length);
        Constructor<?> spring = MutationS3WriteAheadLedger.class.getConstructor(String.class, String.class);
        assertNotNull(spring.getAnnotation(Autowired.class));
        assertNotNull(spring.getParameters()[0].getAnnotation(Value.class));
        assertNotNull(spring.getParameters()[1].getAnnotation(Value.class));
        Constructor<?> testOnly = MutationS3WriteAheadLedger.class.getDeclaredConstructor(Path.class, MutationRunManifest.class);
        assertNull(testOnly.getAnnotation(Autowired.class));
        Constructor<?> internal = MutationS3WriteAheadLedger.class.getDeclaredConstructor(Path.class, MutationRunManifest.class, boolean.class);
        assertNull(internal.getAnnotation(Autowired.class));
    }

    @Test void qaMutationContextCreatesTheLedgerWithoutAManifestAndRefusesPut() {
        S3AsyncClient client = mock(S3AsyncClient.class);
        when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))).thenReturn(CompletableFuture.completedFuture(success()));
        ledgerRunner(client, "qa-mutation").run(context -> {
            assertThat(context).hasSingleBean(MutationS3WriteAheadLedger.class);
            assertThat(context).hasSingleBean(S3AsyncService.class);
            MutationS3WriteAheadLedger ledger = context.getBean(MutationS3WriteAheadLedger.class);
            IllegalStateException rejected = assertThrows(IllegalStateException.class, () -> ledger.reserveBeforePut("booster-qa-mutation", EVENT_KEY));
            assertEquals("trusted mutation run manifest is unavailable", rejected.getMessage());
            assertFalse(Files.exists(Path.of(MutationS3WriteAheadLedger.APPROVED_DIRECTORY).resolve("runs")));
            S3AsyncService service = context.getBean(S3AsyncService.class);
            assertThrows(Exception.class, () -> service.uploadFile("event_images/m-1/1000_abc123abc123_poster.png", new byte[] {1}, "image/png").join());
            verify(client, never()).putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class));
        });
    }

    @Test void profilesOtherThanQaMutationKeepUploadWithoutALedgerBean() {
        S3AsyncClient client = mock(S3AsyncClient.class);
        when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))).thenReturn(CompletableFuture.completedFuture(success()));
        ledgerRunner(client).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(MutationS3WriteAheadLedger.class);
            S3AsyncService service = context.getBean(S3AsyncService.class);
            assertTrue(service.uploadFile("event_images/a.png", new byte[] {1}, "image/png").join().contains("event_images/a.png"));
            verify(client).putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class));
        });
    }

    @Test void missingManifestBlocksUploadAndASymlinkCannotReceiveTheRecord() throws Exception {
        Path approved = Path.of(MutationS3WriteAheadLedger.APPROVED_DIRECTORY);
        boolean approvedExisted = Files.exists(approved);
        MutationS3WriteAheadLedger closed = new MutationS3WriteAheadLedger("", "/var/lib/booster-qa-mutation/s3-ledger-manifest/run-manifest.json");
        assertThrows(IllegalStateException.class, () -> closed.reserveBeforePut("booster-qa-mutation", EVENT_KEY));
        if (!approvedExisted) assertFalse(Files.exists(approved));
        Path outside = Files.createTempDirectory("ledger-outside");
        Files.createDirectories(directory);
        Files.createSymbolicLink(directory.resolve("runs"), outside);
        assertThrows(IllegalStateException.class, () -> ledger("scenario-run").reserveBeforePut("booster-qa-mutation", EVENT_KEY, "scenario-run", null, FIXED));
        assertEquals(0, Files.list(outside).count());
    }

    @Test void productionProfileDoesNotCreateTheLedgerAndUploadsWithoutIt() {
        try (AnnotationConfigApplicationContext inactive = new AnnotationConfigApplicationContext()) {
            inactive.getEnvironment().setActiveProfiles("default");
            inactive.register(MutationS3WriteAheadLedger.class);
            inactive.refresh();
            assertFalse(inactive.getBeanFactory().containsBean(MutationS3WriteAheadLedger.class.getName()) || inactive.getBeansOfType(MutationS3WriteAheadLedger.class).size() > 0);
        }
        S3AsyncClient client = mock(S3AsyncClient.class);
        when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))).thenReturn(CompletableFuture.completedFuture(success()));
        S3AsyncService service = new S3AsyncService(client, new S3StoragePolicy(false, "", ""), "ap-northeast-2", (MutationS3WriteAheadLedger) null);
        ReflectionTestUtils.setField(service, "bucketName", "example-bucket");
        assertTrue(service.uploadFile("event_images/a.png", new byte[] {1}, "image/png").join().contains("event_images/a.png"));
        verify(client).putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class));
    }

    @Test void mutationUploadRefusesPutUntilThePendingRecordExists() {
        MutationS3WriteAheadLedger ledger = ledger("scenario-run");
        S3AsyncClient client = mock(S3AsyncClient.class);
        when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))).thenAnswer(invocation -> {
            assertEquals(UploadState.PENDING_PUT, ledger.currentState(EVENT_KEY));
            return CompletableFuture.completedFuture(success());
        });
        S3AsyncService service = new S3AsyncService(client, new S3StoragePolicy(false, "", "", true, "http://s3mock:9090/booster-qa-mutation", "qa-mutation"), "us-east-1", ledger);
        ReflectionTestUtils.setField(service, "bucketName", "booster-qa-mutation");
        assertTrue(service.uploadFile("event_images/m-1/1000_abc123abc123_poster.png", new byte[] {1}, "image/png").join().contains(EVENT_KEY));
        ledger.failNextWrite();
        S3AsyncClient blocked = mock(S3AsyncClient.class);
        S3AsyncService blockedService = new S3AsyncService(blocked, new S3StoragePolicy(false, "", "", true, "http://s3mock:9090/booster-qa-mutation", "qa-mutation"), "us-east-1", ledger);
        ReflectionTestUtils.setField(blockedService, "bucketName", "booster-qa-mutation");
        assertThrows(Exception.class, () -> blockedService.uploadFile("booth_images/m-1/new.png", new byte[] {1}, "image/png").join());
        verify(blocked, never()).putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class));
    }

    @Test void mutationUploadUsesCreateOnlyHeaderBeforeCallingTheClient() {
        MutationS3WriteAheadLedger ledger = ledger("scenario-run");
        S3AsyncClient client = mock(S3AsyncClient.class);
        when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))).thenAnswer(invocation -> {
            PutObjectRequest request = invocation.getArgument(0);
            assertEquals(List.of("*"), request.overrideConfiguration().orElseThrow().headers().get("If-None-Match"));
            assertEquals(UploadState.PENDING_PUT, ledger.currentState(EVENT_KEY));
            return CompletableFuture.completedFuture(success());
        });
        S3AsyncService service = service(client, ledger);
        assertTrue(service.uploadFile("event_images/m-1/1000_abc123abc123_poster.png", new byte[] {1}, "image/png").join().contains(EVENT_KEY));
        assertEquals(UploadState.PUT_CONFIRMED, ledger.currentState(EVENT_KEY));
    }

    @Test void conditionalConflictIsNotSuccessAndConcurrentConflictStaysUncertain() {
        MutationS3WriteAheadLedger precondition = ledger("scenario-run");
        S3AsyncClient first = mock(S3AsyncClient.class);
        when(first.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))).thenReturn(CompletableFuture.failedFuture(s3Failure(412)));
        assertThrows(Exception.class, () -> service(first, precondition).uploadFile("event_images/m-1/1000_abc123abc123_poster.png", new byte[] {1}, "image/png").join());
        assertEquals(UploadState.PUT_CONFLICT, precondition.currentState(EVENT_KEY));

        MutationS3WriteAheadLedger concurrent = ledger("scenario-run");
        S3AsyncClient second = mock(S3AsyncClient.class);
        when(second.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))).thenReturn(CompletableFuture.failedFuture(s3Failure(409)));
        assertThrows(Exception.class, () -> service(second, concurrent).uploadFile("booth_images/m-1/2000_def456def456_logo.png", new byte[] {1}, "image/png").join());
        assertEquals(UploadState.PUT_UNCERTAIN, concurrent.currentState(BOOTH_KEY));
        verify(first).putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class));
        verify(second).putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class));
    }

    @Test void unverifiedConditionalCreateBlocksBeforeTheSdkIsCalled() {
        MutationS3WriteAheadLedger unverified = new MutationS3WriteAheadLedger(directory,
                new MutationRunManifest(true, "scenario-run", MutationS3WriteAheadLedger.ENGINE_ID,
                        MutationS3WriteAheadLedger.COMPOSE_PROJECT, MutationS3WriteAheadLedger.DATABASE,
                        MutationS3WriteAheadLedger.BUCKET, MutationS3WriteAheadLedger.PREFIX));
        S3AsyncClient client = mock(S3AsyncClient.class);
        assertThrows(Exception.class, () -> service(client, unverified)
                .uploadFile("event_images/m-1/1000_abc123abc123_poster.png", new byte[] {1}, "image/png").join());
        verify(client, never()).putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class));
    }

    @Test void sdkSerializesAndSignsTheConditionalCreateHeaderAgainstAnIsolatedLoopbackServer() throws Exception {
        AtomicReference<String> conditionalHeader = new AtomicReference<>();
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicInteger requests = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            conditionalHeader.set(exchange.getRequestHeaders().getFirst("If-None-Match"));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try (S3AsyncClient client = S3AsyncClient.builder()
                .endpointOverride(URI.create("http://127.0.0.1:" + server.getAddress().getPort()))
                .region(Region.US_EAST_1)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test-access-key", "test-secret-key")))
                .forcePathStyle(true)
                .build()) {
            assertTrue(service(client, ledger("scenario-run"))
                    .uploadFile("event_images/m-1/1000_abc123abc123_poster.png", new byte[] {1}, "image/png")
                    .join().contains(EVENT_KEY));
        } finally {
            server.stop(0);
        }
        assertEquals(1, requests.get());
        assertEquals("*", conditionalHeader.get());
        assertNotNull(authorization.get());
        assertTrue(authorization.get().contains("AWS4-HMAC-SHA256"));
        assertTrue(authorization.get().toLowerCase().contains("signedheaders=") && authorization.get().toLowerCase().contains("if-none-match"));
    }

    private static ApplicationContextRunner ledgerRunner(S3AsyncClient client, String... profiles) {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(MutationS3WriteAheadLedger.class, S3StoragePolicy.class, S3AsyncService.class)
                .withBean(S3AsyncClient.class, () -> client)
                .withPropertyValues(
                        "aws.region=us-east-1",
                        "aws.s3-bucket=booster-qa-mutation",
                        "qa-e2e.enabled=false",
                        "qa-mutation.enabled=false",
                        "qa-mutation.ledger.directory=/var/lib/booster-qa-mutation/s3-ledger",
                        "qa-mutation.ledger.run-manifest=/var/lib/booster-qa-mutation/s3-ledger-manifest/run-manifest.json");
        if (profiles.length > 0) {
            return runner.withInitializer((ConfigurableApplicationContext context) -> context.getEnvironment().setActiveProfiles(profiles)).withPropertyValues(
                    "qa-mutation.enabled=true",
                    "qa-mutation.s3.public-url=http://s3mock:9090/booster-qa-mutation",
                    "qa-mutation.s3.namespace-prefix=qa-mutation");
        }
        return runner.withPropertyValues("aws.s3-bucket=example-bucket", "aws.region=ap-northeast-2");
    }

    private MutationS3WriteAheadLedger ledger(String runId) { return new MutationS3WriteAheadLedger(directory, manifest(runId)); }
    private static MutationRunManifest manifest(String runId) {
        return new MutationRunManifest(true, runId, MutationS3WriteAheadLedger.ENGINE_ID, MutationS3WriteAheadLedger.COMPOSE_PROJECT, MutationS3WriteAheadLedger.DATABASE, MutationS3WriteAheadLedger.BUCKET, MutationS3WriteAheadLedger.PREFIX, true);
    }
    private static CompletableFuture<PutObjectResponse> countedPut(AtomicInteger puts, MutationS3WriteAheadLedger ledger, String key) {
        assertEquals(UploadState.PENDING_PUT, ledger.currentState(key));
        puts.incrementAndGet();
        return CompletableFuture.completedFuture(success());
    }
    private static PutObjectResponse success() {
        return (PutObjectResponse) PutObjectResponse.builder().sdkHttpResponse(SdkHttpResponse.builder().statusCode(200).build()).build();
    }
    private static S3Exception s3Failure(int status) {
        S3Exception.Builder builder = S3Exception.builder();
        builder.statusCode(status);
        return (S3Exception) builder.build();
    }
    private static S3AsyncService service(S3AsyncClient client, MutationS3WriteAheadLedger ledger) {
        S3AsyncService service = new S3AsyncService(client, new S3StoragePolicy(false, "", "", true, "http://s3mock:9090/booster-qa-mutation", "qa-mutation"), "us-east-1", ledger);
        ReflectionTestUtils.setField(service, "bucketName", "booster-qa-mutation");
        return service;
    }
}
