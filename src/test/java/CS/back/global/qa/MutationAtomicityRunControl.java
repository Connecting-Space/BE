package CS.back.global.qa;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Map;

/** Test-only SEED/CRASH run contract; contains no DB credential. */
final class MutationAtomicityRunControl {
 enum Mode { LEGACY, SEED, CRASH, RECOVER;
  static Mode from(String value) { if(value==null||value.isBlank()) return LEGACY; try{return valueOf(value);}catch(IllegalArgumentException e){throw new IllegalStateException("unknown ATOMICITY_RUN_MODE");} }
 }
 record Manifest(int version,String runId,String operationId,long eventId,long memberId,long eventRoleMemberId,String eventKeyJson,String eventKeyHash,String roleKeyJson,String roleKeyHash,String jdbcTarget,String createdAt) { }
 static final int VERSION=1;
 static void requireCrashEnvironment(Map<String,String> env) {
  if(env.get("ATOMICITY_CRASH_CHECKPOINT")==null||env.get("ATOMICITY_CRASH_MARKER_DIRECTORY")==null) throw new IllegalStateException("CRASH mode requires checkpoint and marker directory");
  MutationRollbackCrashCheckpoint.Point.valueOf(env.get("ATOMICITY_CRASH_CHECKPOINT"));
 }
 static void writeNew(Path target, Manifest manifest) {
  if(Files.exists(target)) throw new IllegalStateException("seed manifest already exists");
  try { Files.createDirectories(target.getParent()); Path temp=target.resolveSibling("."+target.getFileName()+".tmp"); byte[] bytes=new ObjectMapper().writeValueAsBytes(manifest);
   try(FileChannel c=FileChannel.open(temp,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){c.write(ByteBuffer.wrap(bytes));c.force(true);} try{Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(temp,target);}
  }catch(IOException e){throw new IllegalStateException("manifest fsync/publication failed",e);}
 }
 static Manifest read(Path target) {
  try { Manifest m=new ObjectMapper().readValue(Files.readAllBytes(target),Manifest.class); if(m.version()!=VERSION||m.runId().isBlank()||m.operationId().isBlank()||m.eventId()<=0||m.memberId()<=0||m.eventRoleMemberId()<=0||m.jdbcTarget().isBlank()) throw new IllegalStateException("invalid crash manifest"); return m; }catch(IOException e){throw new IllegalStateException("manifest missing or unreadable",e);}
 }
 static Manifest create(String run,String operation,long event,long member,String eventKey,String eventHash,String roleKey,String roleHash,String target){return new Manifest(VERSION,run,operation,event,member,member,eventKey,eventHash,roleKey,roleHash,target,Instant.now().toString());}
 record RecoverySnapshot(boolean journalPrepared, boolean journalFinal, boolean eventPresent, boolean rolePresent, int ownershipRows, boolean ownershipRolledBack, boolean identityValid) { }
 enum RecoveryDecision { ROLLBACK_REQUIRED, JOURNAL_FINALIZATION_REQUIRED, RECOVERY_REJECTED, ALREADY_FINALIZED }
 static RecoveryDecision classify(RecoverySnapshot s) {
  if (!s.identityValid() || !s.journalPrepared() || s.ownershipRows()!=2) return RecoveryDecision.RECOVERY_REJECTED;
  if (s.journalFinal()) return s.eventPresent()||s.rolePresent() ? RecoveryDecision.RECOVERY_REJECTED : RecoveryDecision.ALREADY_FINALIZED;
  if (s.eventPresent() && s.rolePresent() && !s.ownershipRolledBack()) return RecoveryDecision.ROLLBACK_REQUIRED;
  if (!s.eventPresent() && !s.rolePresent() && s.ownershipRolledBack()) return RecoveryDecision.JOURNAL_FINALIZATION_REQUIRED;
  return RecoveryDecision.RECOVERY_REJECTED;
 }
 static void appendFinalization(Path journal, Manifest manifest, String phase) {
  String line="{\"phase\":\""+phase+"\",\"runId\":\""+manifest.runId()+"\",\"operationId\":\""+manifest.operationId()+"\",\"eventId\":"+manifest.eventId()+"}\n";
  try(FileChannel c=FileChannel.open(journal,StandardOpenOption.CREATE,StandardOpenOption.WRITE,StandardOpenOption.APPEND)){c.write(ByteBuffer.wrap(line.getBytes(StandardCharsets.UTF_8)));c.force(true);}catch(IOException e){throw new IllegalStateException("journal finalization fsync failed",e);}
 }

}
