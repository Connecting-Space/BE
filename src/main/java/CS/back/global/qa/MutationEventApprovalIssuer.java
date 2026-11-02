package CS.back.global.qa;

import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.env.Environment;

/** 공개 endpoint가 아닌, 승인된 VM-local QA 실행기만 호출하는 manifest 발급 유틸리티다. */
public final class MutationEventApprovalIssuer {
    /** 게시 결과. directory fsync가 platform에서 지원되지 않을 때만 false다. */
    public record PublicationResult(boolean directoryFsync) {}
    private static final Set<PosixFilePermission> OWNER_READ_WRITE = PosixFilePermissions.fromString("rw-------");
    private MutationEventApprovalIssuer() {}
    /**
     * The issuer is deliberately not a Spring bean or HTTP endpoint.  A
     * separately approved VM-local QA executor must provide the HMAC key and
     * an Environment that actually selected qa-mutation.
     */
    public static MutationEventRunContext issueForQaMutation(Environment environment, String runId, String operationId, long organizerId, String signingKey, Clock clock, long ttlSeconds) {
        if (environment == null || Arrays.stream(environment.getActiveProfiles()).noneMatch("qa-mutation"::equals)) {
            throw new IllegalStateException("Mutation manifest issuance is unavailable outside qa-mutation");
        }
        return issue(runId, operationId, organizerId, signingKey, clock, ttlSeconds);
    }

    /** Package-private so only the QA package's test-only fixtures can bypass Environment wiring. */
    static MutationEventRunContext issue(String runId,String operationId,long organizerId,String signingKey,Clock clock,long ttlSeconds) {
        if (signingKey==null||signingKey.isBlank()||ttlSeconds<=0||ttlSeconds>300) throw new IllegalArgumentException("invalid Mutation issuer input");
        long now=clock.instant().getEpochSecond();
        MutationEventRunContext unsigned=new MutationEventRunContext(true,"manifest-"+UUID.randomUUID(),runId,operationId,MutationEventOwnershipService.ENGINE_ID,MutationEventOwnershipService.COMPOSE_PROJECT,MutationEventOwnershipService.DATABASE,organizerId,MutationEventRunContext.OPERATION,false,false,now,now+ttlSeconds,"");
        if(!unsigned.matchesApprovedTarget()) throw new IllegalArgumentException("issuer target is not approved");
        return new MutationEventRunContext(unsigned.approved(),unsigned.manifestId(),unsigned.runId(),unsigned.operationId(),unsigned.engineId(),unsigned.composeProject(),unsigned.mysqlDatabase(),unsigned.organizerMemberId(),unsigned.allowedOperation(),unsigned.imagesAllowed(),unsigned.judgingEnabled(),unsigned.issuedAtEpochSecond(),unsigned.expiresAtEpochSecond(),MutationEventRunContext.hmac(signingKey,unsigned.canonical()));
    }
    /**
     * Same-directory hard-link publication keeps the completed, fsync'd inode
     * create-only: unlike a rename, it cannot replace an existing manifest.
     */
    public static PublicationResult writeNew(Path path, MutationEventRunContext manifest) {
        Path target = path.toAbsolutePath().normalize();
        Path parent = target.getParent();
        if (parent == null || !target.getFileName().toString().equals(path.getFileName().toString())) {
            throw new IllegalArgumentException("invalid Mutation manifest target");
        }
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) throw new IllegalStateException("approved Mutation manifest already exists");
        try {
            Files.createDirectories(parent);
            Path temp=Files.createTempFile(parent,"."+target.getFileName()+".",".tmp",
                    PosixFilePermissions.asFileAttribute(OWNER_READ_WRITE));
            byte[] payload=json(manifest).getBytes(StandardCharsets.UTF_8);
            try {
                Files.setPosixFilePermissions(temp, OWNER_READ_WRITE);
                try(FileChannel c=FileChannel.open(temp,StandardOpenOption.WRITE)) { c.write(ByteBuffer.wrap(payload)); c.force(true); }
                try { Files.createLink(target,temp); }
                catch (FileAlreadyExistsException duplicate) { throw new IllegalStateException("approved Mutation manifest already exists",duplicate); }
                return new PublicationResult(forceDirectory(parent));
            } finally { Files.deleteIfExists(temp); }
        } catch(IllegalStateException e) { throw e; }
        catch(Exception e) { throw new IllegalStateException("Mutation manifest publication failed",e); }
    }
    private static boolean forceDirectory(Path directory) throws java.io.IOException {
        try (FileChannel channel = FileChannel.open(directory, StandardOpenOption.READ)) { channel.force(true); return true; }
        catch (UnsupportedOperationException unsupported) { return false; }
    }
    static String json(MutationEventRunContext m) { return "{\"approved\":true,\"manifestId\":\""+m.manifestId()+"\",\"runId\":\""+m.runId()+"\",\"operationId\":\""+m.operationId()+"\",\"engineId\":\""+m.engineId()+"\",\"composeProject\":\""+m.composeProject()+"\",\"mysqlDatabase\":\""+m.mysqlDatabase()+"\",\"organizerMemberId\":"+m.organizerMemberId()+",\"allowedOperation\":\""+m.allowedOperation()+"\",\"imagesAllowed\":false,\"judgingEnabled\":false,\"issuedAtEpochSecond\":"+m.issuedAtEpochSecond()+",\"expiresAtEpochSecond\":"+m.expiresAtEpochSecond()+",\"signature\":\""+m.signature()+"\"}"; }
}
