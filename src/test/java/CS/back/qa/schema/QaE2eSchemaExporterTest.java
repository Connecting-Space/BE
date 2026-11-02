package CS.back.qa.schema;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QaE2eSchemaExporterTest {
    @Test void acceptsCreateOnlySql() {
        assertDoesNotThrow(() -> QaE2eSchemaExporter.validateCreateOnlySql("create table member (id bigint not null);"));
    }
    @Test void rejectsDestructiveSql() {
        assertThrows(IllegalStateException.class, () -> QaE2eSchemaExporter.validateCreateOnlySql("drop table member; create table member(id bigint);"));
    }
    @Test void rejectsDatabaseMutation() {
        assertThrows(IllegalStateException.class, () -> QaE2eSchemaExporter.validateCreateOnlySql("create database production; create table member(id bigint);"));
    }
    @Test void acceptsIndexesAndForeignKeysThatReferenceGeneratedColumns() {
        String ddl = "create table event_schedule (id bigint, start_time datetime, event_id bigint, primary key (id)) engine=InnoDB;" +
                "create index idx_schedule_start on event_schedule (start_time);" +
                "create table event (id bigint, primary key (id)) engine=InnoDB;" +
                "alter table event_schedule add constraint fk_schedule_event foreign key (event_id) references event (id);";
        assertDoesNotThrow(() -> QaE2eSchemaExporter.validateColumnReferences(ddl));
    }
    @Test void rejectsIndexForMissingGeneratedColumn() {
        String ddl = "create table event_schedule (id bigint, start_time datetime, primary key (id)) engine=InnoDB;" +
                "create index idx_schedule_start on event_schedule (start_time_missing);";
        assertThrows(IllegalStateException.class, () -> QaE2eSchemaExporter.validateColumnReferences(ddl));
    }
    @Test void rejectsIdentifiersThatCannotMatchSpringBootRuntimeNaming() {
        assertThrows(IllegalStateException.class, () -> QaE2eSchemaExporter.validateRuntimeIdentifierConventions("create table Board (id bigint, startTime datetime) engine=InnoDB;"));
    }
    @Test void acceptsSpringBootLowercaseUnderscoreIdentifiers() {
        assertDoesNotThrow(() -> QaE2eSchemaExporter.validateRuntimeIdentifierConventions("create table board (id bigint, start_time datetime) engine=InnoDB;"));
    }
}
