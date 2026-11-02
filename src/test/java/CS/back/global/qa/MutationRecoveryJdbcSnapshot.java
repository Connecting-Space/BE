package CS.back.global.qa;
import java.sql.*;

/** Test-only read-only snapshot; adapter remains the only recovery delete path. */
final class MutationRecoveryJdbcSnapshot {
 record Value(MutationAtomicityRunControl.RecoverySnapshot state, String reason) { }
 static Value load(Connection c, MutationAtomicityRunControl.Manifest m, boolean prepared, boolean terminal) {
  try {
   try(PreparedStatement s=c.prepareStatement("select resource_type,event_id,role_member_id,ownership_status,cast(resource_key_json as char),resource_key_sha256 from mutation_run_ownership where run_id=? and operation_id=? order by operation_sequence")){s.setString(1,m.runId());s.setString(2,m.operationId());try(ResultSet r=s.executeQuery()){
    int n=0; boolean rolled=true, valid=true; while(r.next()){n++;String type=r.getString(1);long eid=r.getLong(2);Long mid=r.getObject(3,Long.class);String key=r.getString(5), hash=r.getString(6);String expected="EVENT".equals(type)?MutationEventOwnershipService.canonicalEventKey(eid):MutationEventOwnershipService.canonicalRoleKey(eid,mid); valid &= eid==m.eventId() && (("EVENT".equals(type)&&key.equals(m.eventKeyJson())&&hash.equals(m.eventKeyHash())) || ("EVENT_ROLE".equals(type)&&key.equals(m.roleKeyJson())&&hash.equals(m.roleKeyHash()))) && MutationEventOwnershipService.sha256(expected).equals(hash); rolled &= "ROLLED_BACK".equals(r.getString(4)); }
    boolean event=scalar(c,"select count(*) from event where id=?",m.eventId())==1; boolean role=scalar(c,"select count(*) from event_role where event_id=? and member_id=?",m.eventId(),m.eventRoleMemberId())==1;
    return new Value(new MutationAtomicityRunControl.RecoverySnapshot(prepared,terminal,event,role,n,rolled,valid),valid?"ok":"ownership or resource identity mismatch");
   }}
  }catch(SQLException e){throw new IllegalStateException("recovery snapshot query failed",e);}
 }
 private static int scalar(Connection c,String sql,long... v)throws SQLException{try(PreparedStatement s=c.prepareStatement(sql)){for(int i=0;i<v.length;i++)s.setLong(i+1,v[i]);try(ResultSet r=s.executeQuery()){r.next();return r.getInt(1);}}}
}
