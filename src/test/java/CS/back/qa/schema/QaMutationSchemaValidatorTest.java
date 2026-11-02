package CS.back.qa.schema;

import jakarta.persistence.Entity;
import org.hibernate.cfg.JdbcSettings;
import org.hibernate.cfg.SchemaToolingSettings;
import org.hibernate.engine.jdbc.connections.spi.ConnectionProvider;
import org.hibernate.service.spi.Wrapped;
import org.hibernate.tool.schema.spi.SchemaManagementException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QaMutationSchemaValidatorTest {
    private static final String ALLOWED_URL = "jdbc:mysql://mysql:3306/booster_qa_mutation?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String CANARY = "canary-secret-value";

    @TempDir Path temp;

    @Test void acceptsQaMutationContract() throws Exception {
        SecretFiles files = SecretFiles.create(temp, "mutation_qa_app", CANARY);
        ProbeProvider probe = new ProbeProvider();
        assertDoesNotThrow(() -> QaMutationSchemaValidator.checkContract("qa-mutation", ALLOWED_URL, files.username, files.password));
        QaMutationSchemaValidator.Report report = QaMutationSchemaValidator.execute(args("jdbc:mysql://mysql:3307/booster_qa_mutation", files), probe);
        assertEquals(QaMutationSchemaValidator.Status.BLOCKED, report.status());
        assertEquals(0, probe.attempts);
        assertFalse(report.databaseValidated());
        assertFalse(report.toJson().contains(CANARY));
    }

    @Test void rejectsMalformedJdbcUrl() throws Exception {
        SecretFiles files = SecretFiles.create(temp, "mutation_qa_app", CANARY);
        assertBlocked(files, "jdbc:mysql://mysql:3306/booster_qa_mutation?allowLoadLocalInfile=true");
        assertBlocked(files, "jdbc:postgresql://mysql:3306/booster_qa_mutation");
        assertBlocked(files, "jdbc:mysql://mysql:3306/booster_qa_mutation_extra");
        assertBlocked(files, "jdbc:mysql://mutation_qa_app:" + CANARY + "@mysql:3306/booster_qa_mutation");
        QaMutationSchemaValidator.Report report = blocked(files, "not-a-jdbc-url");
        assertFalse(report.toJson().contains(CANARY));
        assertEquals(QaMutationSchemaValidator.EXIT_BLOCKED, report.exitCode());
    }

    @Test void rejectsDesktopQaDatabase() throws Exception {
        SecretFiles files = SecretFiles.create(temp, "mutation_qa_app", CANARY);
        assertBlocked(files, "jdbc:mysql://127.0.0.1:3306/booster_qa_e2e");
        assertBlocked(files, "jdbc:mysql://localhost:3306/booster_qa_e2e");
    }

    @Test void rejectsProductionAndLocalStagingDatabases() throws Exception {
        SecretFiles files = SecretFiles.create(temp, "mutation_qa_app", CANARY);
        assertBlocked(files, "jdbc:mysql://prod.cluster.amazonaws.com:3306/booster");
        assertBlocked(files, "jdbc:mysql://db.internal.example:3306/production");
        assertBlocked(files, "jdbc:mysql://localhost:3306/booster");
        assertBlocked(files, "jdbc:mysql://host.docker.internal:3306/booster_qa_mutation");
    }

    @Test void rejectsRootUser() throws Exception {
        SecretFiles root = SecretFiles.create(temp, "root\n", CANARY);
        QaMutationSchemaValidator.Report report = blocked(root, ALLOWED_URL);
        assertEquals("ROOT_FORBIDDEN", report.reason());
        assertEquals(QaMutationSchemaValidator.Status.BLOCKED, report.status());
        SecretFiles rootLike = SecretFiles.create(temp.resolve("root-like"), "mutation_qa_root", CANARY);
        assertEquals("ROOT_FORBIDDEN", blocked(rootLike, ALLOWED_URL).reason());
        Path password = temp.resolve("mysql.root-password");
        Files.writeString(password, CANARY + "\n");
        Files.setPosixFilePermissions(password, EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
        SecretFiles app = SecretFiles.create(temp.resolve("app"), "mutation_qa_app", CANARY);
        String[] command = new String[] {"--mode", "qa-mutation", "--jdbc-url", ALLOWED_URL, "--username-file", app.username.toString(), "--password-file", password.toString()};
        QaMutationSchemaValidator.Report namedRoot = QaMutationSchemaValidator.execute(command, new ProbeProvider());
        assertEquals("ROOT_FORBIDDEN", namedRoot.reason());
        assertFalse(namedRoot.toJson().contains(CANARY));
    }

    @Test void rejectsMissingOrUnsafeSecret() throws Exception {
        SecretFiles files = SecretFiles.create(temp, "mutation_qa_app", CANARY);
        Path missing = temp.resolve("missing-secret");
        String[] command = new String[] {"--mode", "qa-mutation", "--jdbc-url", ALLOWED_URL, "--username-file", files.username.toString(), "--password-file", missing.toString()};
        QaMutationSchemaValidator.Report missingReport = QaMutationSchemaValidator.execute(command, new ProbeProvider());
        assertEquals("SECRET_MISSING", missingReport.reason());
        assertEquals(0, missingReport.jdbcConnectionAttempts());
        Path relative = Path.of("mysql.app-password");
        String[] relativeCommand = new String[] {"--mode", "qa-mutation", "--jdbc-url", ALLOWED_URL, "--username-file", files.username.toString(), "--password-file", relative.toString()};
        assertEquals("SECRET_PATH_NOT_ABSOLUTE", QaMutationSchemaValidator.execute(relativeCommand, new ProbeProvider()).reason());
        Path linkedTarget = temp.resolve("linked-secret");
        Files.writeString(linkedTarget, CANARY + "\n");
        Files.setPosixFilePermissions(linkedTarget, EnumSet.of(PosixFilePermission.OWNER_READ));
        Path link = temp.resolve("secret-link");
        Files.createSymbolicLink(link, linkedTarget);
        String[] linkCommand = new String[] {"--mode", "qa-mutation", "--jdbc-url", ALLOWED_URL, "--username-file", files.username.toString(), "--password-file", link.toString()};
        assertEquals("SECRET_SYMLINK_FORBIDDEN", QaMutationSchemaValidator.execute(linkCommand, new ProbeProvider()).reason());
        Files.setPosixFilePermissions(files.password, EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE, PosixFilePermission.OTHERS_WRITE));
        assertEquals("SECRET_PERMISSIONS", blocked(files, ALLOWED_URL).reason());
        String[] passwordArgument = new String[] {"--mode", "qa-mutation", "--jdbc-url", ALLOWED_URL, "--password", CANARY, "--username-file", files.username.toString(), "--password-file", files.password.toString()};
        QaMutationSchemaValidator.Report argument = QaMutationSchemaValidator.execute(passwordArgument, new ProbeProvider());
        assertEquals("PASSWORD_ARGUMENT_FORBIDDEN", argument.reason());
        assertFalse(argument.toJson().contains(CANARY));
    }

    @Test void buildsHibernateMetadataWithoutJdbcAndMatchesExporterScope() throws Exception {
        List<String> exporter = QaE2eSchemaExporter.discoverMappings().stream().map(Class::getName).toList();
        List<String> validator = QaMutationSchemaValidator.mappingTypes().stream().map(Class::getName).toList();
        assertEquals(exporter, validator);
        assertEquals(QaMutationSchemaValidator.fingerprintFor(QaE2eSchemaExporter.discoverMappings()), QaMutationSchemaValidator.mappingFingerprint());
        assertTrue(exporter.contains("CS.back.domain.schedule.entity.EventSchedule"));
        assertTrue(exporter.contains("CS.back.domain.board.entity.Board"));
        assertTrue(exporter.contains("CS.back.global.entity.BaseTimeEntity"));
        assertTrue(exporter.contains("CS.back.domain.event.entity.EventRoleId"));
        long entities = QaE2eSchemaExporter.discoverMappings().stream().filter(type -> type.isAnnotationPresent(Entity.class)).count();
        QaMutationSchemaValidator.MetadataInspection inspection = QaMutationSchemaValidator.inspectMetadata();
        assertEquals(exporter.size(), inspection.mappingCount());
        assertEquals(entities, inspection.entityCount());
        assertEquals(entities, inspection.entityBindings());
        assertEquals(0, inspection.jdbcConnectionAttempts());
        assertFalse(inspection.fingerprint().isBlank());
        Map<String, Object> settings = QaMutationSchemaValidator.metadataSettings(new QaE2eSchemaExporter.NoJdbcConnectionProvider());
        assertEquals(QaE2eSchemaExporter.DIALECT, settings.get(JdbcSettings.DIALECT));
        assertEquals(QaE2eSchemaExporter.PHYSICAL_NAMING_STRATEGY, settings.get(org.hibernate.cfg.AvailableSettings.PHYSICAL_NAMING_STRATEGY));
        assertEquals(QaE2eSchemaExporter.IMPLICIT_NAMING_STRATEGY, settings.get(org.hibernate.cfg.AvailableSettings.IMPLICIT_NAMING_STRATEGY));
        assertFalse(settings.containsValue(QaE2eSchemaExporter.DATABASE));
    }

    @Test void doesNotReferenceApplicationRuntimeStartup() throws Exception {
        String validator = Files.readString(Path.of("src/main/java/CS/back/qa/schema/QaMutationSchemaValidator.java"));
        String guard = Files.readString(Path.of("src/main/java/CS/back/qa/schema/QaMutationJdbcGuard.java"));
        for (String source : List.of(validator, guard)) {
            assertFalse(source.contains("SpringApplication"));
            assertFalse(source.contains("ApplicationContext"));
            assertFalse(source.contains("ApplicationReadyEvent"));
            assertFalse(source.contains("CommandLineRunner"));
            assertFalse(source.contains("ApplicationRunner"));
            assertFalse(source.contains("MongoClient"));
            assertFalse(source.contains("AmazonS3"));
            assertFalse(source.contains("S3Client"));
            assertFalse(source.contains("JavaMailSender"));
            assertFalse(source.contains("getenv"));
        }
        assertFalse(validator.contains("getSchemaCreator"));
        assertFalse(validator.contains("getSchemaMigrator"));
        assertFalse(validator.contains("getSchemaDropper"));
        assertFalse(validator.contains("getSchemaTruncator"));
        assertTrue(validator.contains("getSchemaValidator"));
        assertFalse(validator.contains("DriverManager"));
        for (String classFile : List.of(
                "build/classes/java/main/CS/back/qa/schema/QaMutationSchemaValidator.class",
                "build/classes/java/main/CS/back/qa/schema/QaMutationJdbcGuard.class")) {
            String bytecode = new String(Files.readAllBytes(Path.of(classFile)), StandardCharsets.ISO_8859_1);
            assertFalse(bytecode.contains("org/springframework/boot/SpringApplication"));
            assertFalse(bytecode.contains("org/springframework/context/ApplicationContext"));
            assertFalse(bytecode.contains("CS/back/BackApplication"));
            assertFalse(bytecode.contains("com/mongodb/client/MongoClient"));
        }
        String gradle = Files.readString(Path.of("build.gradle"));
        assertTrue(gradle.contains("mainClass.set('CS.back.BackApplication')"));
        assertTrue(gradle.contains("exclude 'CS/back/BackApplication.class'"));
    }

    @Test void forbidsDdlCreateOrUpdate() throws Exception {
        Map<String, Object> settings = QaMutationSchemaValidator.metadataSettings(new QaE2eSchemaExporter.NoJdbcConnectionProvider());
        assertEquals("none", settings.get(SchemaToolingSettings.HBM2DDL_AUTO));
        assertEquals("none", settings.get(SchemaToolingSettings.JAKARTA_HBM2DDL_DATABASE_ACTION));
        assertEquals("none", settings.get(SchemaToolingSettings.JAKARTA_HBM2DDL_SCRIPTS_ACTION));
        assertFalse(settings.containsKey(SchemaToolingSettings.JAKARTA_HBM2DDL_SCRIPTS_CREATE_TARGET));
        assertFalse(settings.containsKey("hibernate.connection.url"));
        assertFalse(settings.containsKey("hibernate.connection.username"));
        assertFalse(settings.containsKey("hibernate.connection.password"));
        assertFalse(settings.containsKey("jakarta.persistence.jdbc.url"));
        assertFalse(settings.containsKey("jakarta.persistence.jdbc.user"));
        assertFalse(settings.containsKey("jakarta.persistence.jdbc.password"));
        for (Object value : settings.values()) {
            if (value instanceof String text) {
                String lower = text.toLowerCase();
                assertFalse(lower.equals("create") || lower.equals("update") || lower.equals("create-drop") || lower.equals("drop"));
            }
        }
        assertThrows(SQLException.class, () -> QaMutationJdbcGuard.rejectNonReadSql("create table board (id bigint)"));
        assertThrows(SQLException.class, () -> QaMutationJdbcGuard.rejectNonReadSql("alter table board add column extra int"));
        assertThrows(SQLException.class, () -> QaMutationJdbcGuard.rejectNonReadSql("update cooldown_view_count set value = 1"));
        assertThrows(SQLException.class, () -> QaMutationJdbcGuard.rejectNonReadSql("insert into board values (1)"));
        assertThrows(SQLException.class, () -> QaMutationJdbcGuard.rejectNonReadSql("drop table board"));
        assertDoesNotThrow(() -> QaMutationJdbcGuard.rejectNonReadSql("select * from board"));
        try (Connection raw = DriverManager.getConnection("jdbc:h2:mem:qa-mutation-guard;DB_CLOSE_DELAY=-1");
             Connection guarded = QaMutationJdbcGuard.wrap(raw);
             Statement statement = guarded.createStatement()) {
            assertDoesNotThrow(() -> statement.execute("select 1"));
            assertThrows(SQLException.class, () -> statement.execute("create table blocked_ddl(id int)"));
            assertThrows(SQLException.class, () -> statement.execute("update blocked_ddl set id = 1"));
            assertThrows(SQLException.class, () -> statement.execute("insert into blocked_ddl values (1)"));
            assertThrows(SQLException.class, () -> statement.execute("drop table blocked_ddl"));
        }
    }

    @Test void doesNotTreatValidationExceptionAsPass() throws Exception {
        assertEquals(QaMutationSchemaValidator.Status.FAIL, QaMutationSchemaValidator.classify(new SchemaManagementException("Schema-validation: missing column [start_time] in table [event_schedule]")));
        assertEquals(QaMutationSchemaValidator.Status.ERROR, QaMutationSchemaValidator.classify(new SchemaManagementException("Unable to open JDBC Connection for DDL execution", new SQLException("Communications link failure"))));
        assertEquals(QaMutationSchemaValidator.Status.ERROR, QaMutationSchemaValidator.classify(new IllegalStateException("Hibernate entity bindings do not match the schema exporter mapping scope")));
        SecretFiles files = SecretFiles.create(temp, "mutation_qa_app", CANARY);
        ProbeProvider probe = new ProbeProvider();
        QaMutationSchemaValidator.Report report = QaMutationSchemaValidator.execute(args(ALLOWED_URL, files), probe);
        assertEquals(QaMutationSchemaValidator.Status.ERROR, report.status());
        assertFalse(report.databaseValidated());
        assertTrue(probe.attempts >= 1);
        String json = report.toJson();
        assertFalse(json.contains("\"status\": \"PASS\""));
        assertFalse(json.contains(CANARY));
        assertFalse(json.contains("mutation_qa_app"));
        assertEquals("driver said [redacted]", QaMutationSchemaValidator.redact("driver said " + CANARY, List.of(CANARY)));
        assertEquals(QaMutationSchemaValidator.EXIT_ERROR, report.exitCode());
    }

    private static void assertBlocked(SecretFiles files, String url) {
        QaMutationSchemaValidator.Report report = blocked(files, url);
        assertEquals(QaMutationSchemaValidator.Status.BLOCKED, report.status());
        assertEquals("JDBC_URL_REJECTED", report.reason());
        assertFalse(report.databaseValidated());
        assertEquals(0, report.jdbcConnectionAttempts());
        assertFalse(report.toJson().contains(CANARY));
    }

    private static QaMutationSchemaValidator.Report blocked(SecretFiles files, String url) {
        ProbeProvider probe = new ProbeProvider();
        QaMutationSchemaValidator.Report report = QaMutationSchemaValidator.execute(args(url, files), probe);
        assertEquals(0, probe.attempts);
        return report;
    }

    private static String[] args(String url, SecretFiles files) {
        return new String[] {"--mode", "qa-mutation", "--jdbc-url", url, "--username-file", files.username.toString(), "--password-file", files.password.toString()};
    }

    private record SecretFiles(Path username, Path password) {
        static SecretFiles create(Path directory, String username, String password) throws Exception {
            Files.createDirectories(directory);
            Path usernameFile = Files.createTempFile(directory, "username-", ".secret");
            Path passwordFile = Files.createTempFile(directory, "password-", ".secret");
            Files.writeString(usernameFile, username.endsWith("\n") ? username : username + "\n");
            Files.writeString(passwordFile, password + "\n");
            EnumSet<PosixFilePermission> mode = EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
            Files.setPosixFilePermissions(usernameFile, mode);
            Files.setPosixFilePermissions(passwordFile, mode);
            return new SecretFiles(usernameFile, passwordFile);
        }
    }

    private static final class ProbeProvider implements ConnectionProvider, Wrapped {
        int attempts;
        @Override public Connection getConnection() throws SQLException { attempts++; throw new SQLException("communications link failure"); }
        @Override public void closeConnection(Connection connection) { }
        @Override public boolean supportsAggressiveRelease() { return false; }
        @Override public boolean isUnwrappableAs(Class<?> type) { return false; }
        @Override public <T> T unwrap(Class<T> type) { throw new IllegalArgumentException("unwrap is forbidden"); }
    }
}
