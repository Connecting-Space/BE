package CS.back.global.qa;

import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleId;
import CS.back.global.qa.local.LocalIsolatedMutationManifest;
import CS.back.global.qa.local.LocalIsolatedMutationManifestStore;
import CS.back.global.qa.local.LocalIsolatedMutationTarget;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.Clock;
import java.util.HexFormat;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/**
 * qa-mutation에서만 approved manifest를 요구하고 event/event_role ownership을
 * caller의 MySQL transaction 안에 남긴다. HTTP header나 request body의 run id는
 * 이 경계에 들어오지 않는다.
 */
@Component
public class MutationEventOwnershipService {
    static final String ENGINE_ID = "358756e5-d0b6-4e79-9c90-599b3a10f223";
    static final String COMPOSE_PROJECT = "booster-qa-mutation";
    static final String DATABASE = "booster_qa_mutation";
    private static final String CREATED = "CREATED";
    private final Environment environment;
    private final MutationEventOwnershipRepository repository;
    private final String manifestPath;
    private final String signingKey;
    private final String localManifestPath;
    private final String localSigningKey;

    @Autowired
    public MutationEventOwnershipService(
            Environment environment,
            MutationEventOwnershipRepository repository,
            @Value("${qa-mutation.event-ownership.run-manifest:/var/lib/booster-qa-mutation/s3-ledger-manifest/event-ownership-run-manifest.json}") String manifestPath,
            @Value("${qa-mutation.event-ownership.manifest-hmac-key:}") String signingKey,
            @Value("${qa-local-mutation.event-ownership.run-manifest:/var/lib/booster-qa-local/manifest/event-ownership-run-manifest.json}") String localManifestPath,
            @Value("${qa-local-mutation.event-ownership.manifest-hmac-key:}") String localSigningKey) {
        this.environment = environment;
        this.repository = repository;
        this.manifestPath = manifestPath;
        this.signingKey = signingKey;
        this.localManifestPath = localManifestPath;
        this.localSigningKey = localSigningKey;
    }

    /** Strict-path test compatibility; production injection always uses the explicit local inputs above. */
    MutationEventOwnershipService(Environment environment, MutationEventOwnershipRepository repository, String manifestPath, String signingKey) {
        this(environment, repository, manifestPath, signingKey,
                "/var/lib/booster-qa-local/manifest/event-ownership-run-manifest.json", "");
    }

    /** Returns null in every non-mutation profile, preserving ordinary event creation. */
    public MutationEventRunContext requireApprovedImagelessEventRun(long authenticatedMemberId, List<MultipartFile> images) {
        if (!isQaMutation() && !isQaLocalMutation()) return null;
        if (images != null && !images.isEmpty()) throw new IllegalStateException("qa-mutation approved event run forbids image uploads");
        if (isQaLocalMutation()) return requireApprovedLocalRun(authenticatedMemberId);
        MutationEventRunContext context = MutationEventRunContext.read(Path.of(manifestPath), signingKey, Clock.systemUTC());
        if (!context.matchesApprovedTarget()) throw new IllegalStateException("Mutation event run manifest does not match the approved target or operation");
        if (context.organizerMemberId() != authenticatedMemberId) throw new IllegalStateException("Mutation event run organizer does not match the authenticated member");
        if (!TransactionSynchronizationManager.isActualTransactionActive()) throw new IllegalStateException("Mutation manifest consumption must share the event MySQL transaction");
        repository.claim(context);
        return context;
    }

    /** Must run after EventRepository.flush() while EventServiceImpl's transaction is active. */
    public void recordCreatedEventAndOrganizer(MutationEventRunContext context, Event event, EventRole role) {
        if (context == null) return;
        if (!isQaMutation() && !isQaLocalMutation()) throw new IllegalStateException("Mutation ownership recording is unavailable outside approved mutation profiles");
        if (!TransactionSynchronizationManager.isActualTransactionActive()) throw new IllegalStateException("Mutation ownership must share the event MySQL transaction");
        if (event.getId() == null || role.getId() == null || role.getId().getEventId() == null || role.getId().getMemberId() == null) throw new IllegalStateException("event and organizer primary keys must be assigned before ownership recording");
        if (!event.getId().equals(role.getId().getEventId()) || context.organizerMemberId() != role.getId().getMemberId()) throw new IllegalStateException("event organizer ownership does not match the approved run");
        Instant now = Instant.now();
        repository.insert(eventRow(context, event, now));
        repository.insert(roleRow(context, event, role.getId(), now));
    }

    private MutationEventOwnershipRepository.MutationEventOwnershipRow eventRow(MutationEventRunContext context, Event event, Instant now) {
        String structuredKey = canonicalEventKey(event.getId());
        return new MutationEventOwnershipRepository.MutationEventOwnershipRow(
                context.runId(), context.operationId(), 1, "EVENT", event.getId(), null,
                context.organizerMemberId(), CREATED, stateHash(event.getId(), null, event), structuredKey, sha256(structuredKey), now);
    }

    private MutationEventOwnershipRepository.MutationEventOwnershipRow roleRow(MutationEventRunContext context, Event event, EventRoleId roleId, Instant now) {
        String structuredKey = canonicalRoleKey(roleId.getEventId(), roleId.getMemberId());
        return new MutationEventOwnershipRepository.MutationEventOwnershipRow(
                context.runId(), context.operationId(), 2, "EVENT_ROLE", roleId.getEventId(), roleId.getMemberId(),
                context.organizerMemberId(), CREATED, stateHash(event.getId(), roleId.getMemberId(), event), structuredKey, sha256(structuredKey), now);
    }

    static String canonicalEventKey(long eventId) { return "{\"resourceType\":\"EVENT\",\"eventId\":" + eventId + "}"; }
    static String canonicalRoleKey(long eventId, long memberId) { return "{\"resourceType\":\"EVENT_ROLE\",\"eventId\":" + eventId + ",\"memberId\":" + memberId + "}"; }

    private static String stateHash(long eventId, Long roleMemberId, Event event) {
        return sha256("{\"eventId\":" + eventId + ",\"roleMemberId\":" + (roleMemberId == null ? "null" : roleMemberId) + ",\"title\":" + json(event.getTitle()) + ",\"startDate\":" + json(String.valueOf(event.getStartDate())) + ",\"endDate\":" + json(String.valueOf(event.getEndDate())) + ",\"location\":" + json(event.getLocation()) + "}");
    }

    private static String json(String value) { return "\"" + (value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")) + "\""; }
    static String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }
    private boolean isQaMutation() { return List.of(environment.getActiveProfiles()).contains("qa-mutation"); }
    private boolean isQaLocalMutation() { return List.of(environment.getActiveProfiles()).contains("qa-local-mutation"); }

    private MutationEventRunContext requireApprovedLocalRun(long authenticatedMemberId) {
        LocalIsolatedMutationTarget observed = new LocalIsolatedMutationTarget(
                property("qa-local-mutation.target.target-id"), property("qa-local-mutation.target.docker-context"), property("qa-local-mutation.target.engine-id"), property("qa-local-mutation.target.compose-project"),
                property("qa-local-mutation.target.network-id"), property("qa-local-mutation.target.be-container-id"), property("qa-local-mutation.target.mysql-container-id"), property("qa-local-mutation.target.mysql-instance-id"),
                property("qa-local-mutation.target.mysql-database"), property("qa-local-mutation.target.schema-id"), property("qa-local-mutation.target.be-image-id"));
        LocalIsolatedMutationManifest manifest = LocalIsolatedMutationManifestStore.read(Path.of(localManifestPath), localSigningKey, observed, Clock.systemUTC());
        if (manifest.organizerMemberId() != authenticatedMemberId) throw new IllegalStateException("local Mutation manifest organizer does not match the authenticated member");
        if (!TransactionSynchronizationManager.isActualTransactionActive()) throw new IllegalStateException("local Mutation manifest consumption must share the event MySQL transaction");
        MutationEventRunContext context = new MutationEventRunContext(true, manifest.manifestId(), manifest.runId(), manifest.operationId(),
                observed.engineId(), observed.composeProject(), observed.mysqlDatabase(), manifest.organizerMemberId(), MutationEventRunContext.OPERATION, false, false,
                manifest.issuedAtEpochSecond(), manifest.expiresAtEpochSecond(), manifest.signature());
        repository.claim(context);
        return context;
    }
    private String property(String name) { return environment.getProperty(name, ""); }
}
