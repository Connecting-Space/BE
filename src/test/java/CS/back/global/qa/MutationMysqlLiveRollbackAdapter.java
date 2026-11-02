package CS.back.global.qa;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * E.8-AZ-R8 전용 JDBC rollback adapter. production Bean/endpoint가 아니며,
 * atomicity-mysql 내부 DNS와 test-only journal을 모두 요구한다.
 */
final class MutationMysqlLiveRollbackAdapter {
    enum FailurePoint { NONE, AFTER_ROLE_DELETE }
    record Outcome(String status, long eventId, long organizerId) { }
    private record Ownership(long id, String resourceType, long eventId, Long roleMemberId,
                             String state, String keyJson, String keyHash) { }

    private final String url;
    private final String user;
    private final String password;
    private final Path journal;
    private final MutationRollbackCrashCheckpoint checkpoint;

    MutationMysqlLiveRollbackAdapter(String url, String user, String password, Path journal) { this(url, user, password, journal, MutationRollbackCrashCheckpoint.noop()); }
    MutationMysqlLiveRollbackAdapter(String url, String user, String password, Path journal, MutationRollbackCrashCheckpoint checkpoint) {
        if (!url.contains("//atomicity-mysql:3306/booster_qa_mutation")) {
            throw new IllegalStateException("test-only rollback adapter refuses a non-isolated JDBC target");
        }
        this.url = url; this.user = user; this.password = password; this.journal = journal; this.checkpoint = checkpoint;
    }

    Outcome rollback(String runId, String operationId, FailurePoint failurePoint) {
        writeJournal("PREPARED", runId, operationId, null);
        checkpoint.reached(MutationRollbackCrashCheckpoint.Point.PRE_TRANSACTION, runId, operationId, journal);
        try (Connection connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try {
                List<Ownership> rows = loadForUpdate(connection, runId, operationId);
                if (isAlreadyRolledBack(rows)) {
                    connection.commit();
                    writeJournal("ALREADY_ROLLED_BACK", runId, operationId, rows.getFirst().eventId());
                    return new Outcome("already-rolled-back", rows.getFirst().eventId(), rows.get(1).roleMemberId());
                }
                Validated target = validateOwnedRows(connection, runId, operationId, rows);
                verifyCurrentRowsLocked(connection, target);
                int roleDeleted = update(connection, "delete from event_role where event_id=? and member_id=?", target.eventId(), target.organizerId());
                if (roleDeleted != 1) throw new IllegalStateException("exact EventRole delete affected " + roleDeleted + " rows");
                checkpoint.reached(MutationRollbackCrashCheckpoint.Point.AFTER_EVENT_ROLE_DELETE, runId, operationId, journal);
                if (failurePoint == FailurePoint.AFTER_ROLE_DELETE) throw new IllegalStateException("injected rollback failure after EventRole delete");
                int eventDeleted = update(connection, "delete from event where id=?", target.eventId());
                if (eventDeleted != 1) throw new IllegalStateException("exact Event delete affected " + eventDeleted + " rows");
                int ownershipUpdated = update(connection, "update mutation_run_ownership set ownership_status='ROLLED_BACK', updated_at=now(6) where run_id=? and operation_id=? and ownership_status='CREATED'", runId, operationId);
                if (ownershipUpdated != 2) throw new IllegalStateException("ownership audit update affected " + ownershipUpdated + " rows");
                connection.commit();
                checkpoint.reached(MutationRollbackCrashCheckpoint.Point.AFTER_DB_COMMIT_BEFORE_JOURNAL, runId, operationId, journal);
                writeJournal("COMMITTED", runId, operationId, target.eventId());
                return new Outcome("applied", target.eventId(), target.organizerId());
            } catch (RuntimeException | SQLException failure) {
                connection.rollback();
                writeJournal("ROLLED_BACK", runId, operationId, null);
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("test-only rollback JDBC failure", failure);
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("test-only rollback JDBC connection failure", failure);
        }
    }

    private List<Ownership> loadForUpdate(Connection connection, String runId, String operationId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("select id, resource_type, event_id, role_member_id, ownership_status, cast(resource_key_json as char), resource_key_sha256 from mutation_run_ownership where run_id=? and operation_id=? order by operation_sequence for update")) {
            statement.setString(1, runId); statement.setString(2, operationId);
            try (ResultSet result = statement.executeQuery()) {
                List<Ownership> rows = new ArrayList<>();
                while (result.next()) rows.add(new Ownership(result.getLong(1), result.getString(2), result.getLong(3), result.getObject(4, Long.class), result.getString(5), result.getString(6), result.getString(7)));
                return rows;
            }
        }
    }

    private boolean isAlreadyRolledBack(List<Ownership> rows) {
        return rows.size() == 2 && rows.stream().allMatch(row -> "ROLLED_BACK".equals(row.state()));
    }

    private Validated validateOwnedRows(Connection connection, String runId, String operationId, List<Ownership> rows) throws SQLException {
        if (rows.size() != 2) throw new IllegalStateException("ownership lookup requires exactly two rows");
        Ownership event = rows.stream().filter(row -> "EVENT".equals(row.resourceType())).findFirst().orElseThrow(() -> new IllegalStateException("EVENT ownership missing"));
        Ownership role = rows.stream().filter(row -> "EVENT_ROLE".equals(row.resourceType())).findFirst().orElseThrow(() -> new IllegalStateException("EVENT_ROLE ownership missing"));
        if (!"CREATED".equals(event.state()) || !"CREATED".equals(role.state())) throw new IllegalStateException("ownership state is not rollbackable");
        if (event.eventId() != role.eventId() || role.roleMemberId() == null) throw new IllegalStateException("ownership rows do not identify one Event/EventRole");
        String expectedEventKey = MutationEventOwnershipService.canonicalEventKey(event.eventId());
        String expectedRoleKey = MutationEventOwnershipService.canonicalRoleKey(role.eventId(), role.roleMemberId());
        if (!MutationEventOwnershipService.sha256(expectedEventKey).equals(event.keyHash()) || !matchesJsonKey(connection, event.id(), "EVENT", event.eventId(), null)) throw new IllegalStateException("EVENT resource key/hash mismatch");
        if (!MutationEventOwnershipService.sha256(expectedRoleKey).equals(role.keyHash()) || !matchesJsonKey(connection, role.id(), "EVENT_ROLE", role.eventId(), role.roleMemberId())) throw new IllegalStateException("EVENT_ROLE resource key/hash mismatch");
        try (PreparedStatement statement = connection.prepareStatement("select count(*) from mutation_run_ownership where run_id<>? and resource_key_sha256 in (?, ?)") ) {
            statement.setString(1, runId); statement.setString(2, event.keyHash()); statement.setString(3, role.keyHash());
            try (ResultSet result = statement.executeQuery()) { result.next(); if (result.getInt(1) != 0) throw new IllegalStateException("another run owns a requested resource"); }
        }
        return new Validated(event.eventId(), role.roleMemberId());
    }

    private boolean matchesJsonKey(Connection connection, long ownershipId, String type, long eventId, Long memberId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("select json_unquote(json_extract(resource_key_json, '$.resourceType')), json_extract(resource_key_json, '$.eventId'), json_extract(resource_key_json, '$.memberId') from mutation_run_ownership where id=?")) {
            statement.setLong(1, ownershipId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next() || !type.equals(result.getString(1)) || eventId != result.getLong(2)) return false;
                Long actualMember = result.getObject(3, Long.class);
                return memberId == null ? actualMember == null : memberId.equals(actualMember);
            }
        }
    }

    private void verifyCurrentRowsLocked(Connection connection, Validated target) throws SQLException {
        try (PreparedStatement event = connection.prepareStatement("select id from event where id=? for update")) {
            event.setLong(1, target.eventId()); try (ResultSet result = event.executeQuery()) { if (!result.next()) throw new IllegalStateException("owned Event is missing"); }
        }
        int roleCount = singleInt(connection, "select count(*) from event_role where event_id=?", target.eventId());
        if (roleCount != 1) throw new IllegalStateException("unexpected EventRole child count " + roleCount);
        int exactRole = singleInt(connection, "select count(*) from event_role where event_id=? and member_id=?", target.eventId(), target.organizerId());
        if (exactRole != 1) throw new IllegalStateException("owned EventRole is missing or changed");
        try (PreparedStatement statement = connection.prepareStatement("select table_name, column_name from information_schema.key_column_usage where referenced_table_schema=database() and referenced_table_name='event'")) {
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    String table = result.getString(1); String column = result.getString(2);
                    if ("event_role".equals(table)) continue;
                    int children = singleInt(connection, "select count(*) from `" + table + "` where `" + column + "`=?", target.eventId());
                    if (children != 0) throw new IllegalStateException("unexpected child reference blocks rollback: " + table + "." + column);
                }
            }
        }
    }

    private int singleInt(Connection connection, String sql, long... values) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < values.length; index++) statement.setLong(index + 1, values[index]);
            try (ResultSet result = statement.executeQuery()) { if (!result.next()) throw new IllegalStateException("missing scalar query row"); return result.getInt(1); }
        }
    }
    private int update(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < values.length; index++) { if (values[index] instanceof Long value) statement.setLong(index + 1, value); else statement.setString(index + 1, (String) values[index]); }
            return statement.executeUpdate();
        }
    }
    private void writeJournal(String phase, String runId, String operationId, Long eventId) {
        String line = "{\"phase\":\"" + phase + "\",\"runId\":\"" + runId + "\",\"operationId\":\"" + operationId + "\",\"eventId\":" + (eventId == null ? "null" : eventId) + "}\n";
        try (FileChannel channel = FileChannel.open(journal, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND)) {
            channel.write(ByteBuffer.wrap(line.getBytes(StandardCharsets.UTF_8))); channel.force(true);
        } catch (IOException failure) { throw new IllegalStateException("recovery journal fsync failed", failure); }
    }
    private record Validated(long eventId, long organizerId) { }
}
