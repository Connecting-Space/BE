package CS.back.qa.schema;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.cfg.JdbcSettings;
import org.hibernate.cfg.SchemaToolingSettings;
import org.hibernate.engine.jdbc.connections.spi.ConnectionProvider;
import org.hibernate.mapping.Column;
import org.hibernate.mapping.PersistentClass;
import org.hibernate.service.spi.Wrapped;
import org.hibernate.tool.schema.spi.ContributableMatcher;
import org.hibernate.tool.schema.spi.ExecutionOptions;
import org.hibernate.tool.schema.spi.SchemaManagementException;
import org.hibernate.tool.schema.spi.SchemaManagementTool;
import org.hibernate.tool.schema.spi.SchemaManagementToolCoordinator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Standalone schema check for the mutation QA database.
 * It builds the same Hibernate metadata as {@link QaE2eSchemaExporter} and then calls only the schema validator.
 * Metadata construction by itself is never reported as PASS.
 */
public final class QaMutationSchemaValidator {
    public static final int EXIT_PASS = 0;
    public static final int EXIT_FAIL = 2;
    public static final int EXIT_BLOCKED = 3;
    public static final int EXIT_ERROR = 4;
    static final String MODE = "qa-mutation";
    static final String ALLOWED_JDBC_URL = "jdbc:mysql://mysql:3306/booster_qa_mutation";
    static final String ALLOWED_DATABASE = "booster_qa_mutation";
    static final String APP_USERNAME = "mutation_qa_app";
    private static final Set<String> QUERY_KEYS = Set.of("useSSL", "allowPublicKeyRetrieval", "serverTimezone", "characterEncoding", "connectionTimeZone", "useUnicode", "tcpKeepAlive");
    private static final Set<String> BOOLEAN_KEYS = Set.of("useSSL", "allowPublicKeyRetrieval", "useUnicode", "tcpKeepAlive");

    private QaMutationSchemaValidator() { }

    public static void main(String[] args) {
        Report report = execute(args);
        String json = report.toJson();
        if (report.resultFile() != null) {
            try {
                Files.writeString(report.resultFile(), json, StandardCharsets.UTF_8);
            } catch (IOException exception) {
                System.out.println(Report.error("RESULT_FILE_UNWRITABLE", MappingScope.empty(), 0, null, "").toJson());
                System.exit(EXIT_ERROR);
            }
        }
        System.out.println(json);
        System.exit(report.exitCode());
    }

    static Report execute(String[] args) { return execute(args, null); }

    static Report execute(String[] args, ConnectionProvider override) {
        Arguments arguments;
        try {
            arguments = Arguments.parse(args);
            checkMode(arguments.mode());
            checkJdbcUrl(arguments.jdbcUrl());
            if (arguments.resultFile() != null) checkResultFile(arguments.resultFile(), arguments.usernameFile(), arguments.passwordFile());
        } catch (BlockedException exception) {
            return Report.blocked(exception.reason, tryScope(), null);
        }
        LoadedSecret secret;
        try {
            secret = LoadedSecret.read(arguments.usernameFile(), arguments.passwordFile());
        } catch (BlockedException exception) {
            return Report.blocked(exception.reason, tryScope(), arguments.resultFile());
        }
        try {
            return validate(arguments, secret, override);
        } finally {
            secret.wipe();
        }
    }

    static void checkContract(String mode, String jdbcUrl, Path usernameFile, Path passwordFile) {
        checkMode(mode);
        checkJdbcUrl(jdbcUrl);
        LoadedSecret secret = LoadedSecret.read(usernameFile, passwordFile);
        secret.wipe();
    }

    static List<Class<?>> mappingTypes() throws IOException, ClassNotFoundException { return QaE2eSchemaExporter.discoverMappings(); }

    static String mappingFingerprint() throws IOException, ClassNotFoundException { return fingerprintFor(mappingTypes()); }

    static MetadataInspection inspectMetadata() throws Exception {
        QaE2eSchemaExporter.NoJdbcConnectionProvider provider = new QaE2eSchemaExporter.NoJdbcConnectionProvider();
        Map<String, Object> settings = metadataSettings(provider);
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder().applySettings(settings).build();
        try {
            MappingScope scope = MappingScope.capture();
            Metadata metadata = buildMetadata(registry, scope.types());
            assertEquivalent(metadata, scope.types());
            if (provider.connectionAttempts.get() != 0) throw new IllegalStateException("metadata build requested JDBC");
            return new MetadataInspection(scope.types().size(), scope.entityCount(), metadata.getEntityBindings().size(), scope.fingerprint(), provider.connectionAttempts.get());
        } finally { StandardServiceRegistryBuilder.destroy(registry); }
    }

    static Map<String, Object> metadataSettings(ConnectionProvider provider) {
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put(JdbcSettings.DIALECT, QaE2eSchemaExporter.DIALECT);
        settings.put(AvailableSettings.PHYSICAL_NAMING_STRATEGY, QaE2eSchemaExporter.PHYSICAL_NAMING_STRATEGY);
        settings.put(AvailableSettings.IMPLICIT_NAMING_STRATEGY, QaE2eSchemaExporter.IMPLICIT_NAMING_STRATEGY);
        settings.put(JdbcSettings.ALLOW_METADATA_ON_BOOT, false);
        settings.put(JdbcSettings.CONNECTION_PROVIDER, provider);
        settings.put(JdbcSettings.SHOW_SQL, false);
        settings.put(JdbcSettings.FORMAT_SQL, false);
        settings.put(SchemaToolingSettings.JAKARTA_HBM2DDL_DATABASE_ACTION, "none");
        settings.put(SchemaToolingSettings.JAKARTA_HBM2DDL_SCRIPTS_ACTION, "none");
        settings.put(SchemaToolingSettings.HBM2DDL_AUTO, "none");
        settings.put("javax.persistence.schema-generation.database.action", "none");
        settings.put("javax.persistence.schema-generation.scripts.action", "none");
        settings.put("hibernate.hbm2ddl.import_files", "");
        settings.put(SchemaToolingSettings.HBM2DDL_SKIP_DEFAULT_IMPORT_FILE, true);
        settings.put(SchemaToolingSettings.HBM2DDL_HALT_ON_ERROR, true);
        return settings;
    }

    static Status classify(Throwable throwable) {
        if (throwable instanceof BlockedException) return Status.BLOCKED;
        Throwable cursor = throwable;
        while (cursor != null) {
            String message = cursor.getMessage();
            if (message != null && message.contains("Schema-validation:")) return Status.FAIL;
            cursor = cursor.getCause();
        }
        return Status.ERROR;
    }

    private static Report validate(Arguments arguments, LoadedSecret secret, ConnectionProvider override) {
        List<String> redactions = new ArrayList<>();
        redactions.add(secret.username());
        redactions.add(secret.password());
        char[] password = secret.copyPassword();
        ConnectionProvider delegate = override;
        QaMutationJdbcGuard.SecretConnectionProvider opened = null;
        if (delegate == null) opened = QaMutationJdbcGuard.open(arguments.jdbcUrl(), secret.username(), password);
        else Arrays.fill(password, '\0');
        if (delegate == null) delegate = opened;
        CountingConnectionProvider counting = new CountingConnectionProvider(delegate);
        StandardServiceRegistry registry = null;
        try {
            Map<String, Object> settings = metadataSettings(counting);
            registry = new StandardServiceRegistryBuilder().applySettings(settings).build();
            MappingScope scope = MappingScope.capture();
            Metadata metadata = buildMetadata(registry, scope.types());
            assertEquivalent(metadata, scope.types());
            SchemaManagementTool tool = registry.getService(SchemaManagementTool.class);
            if (tool == null) return Report.error("SCHEMA_TOOL_MISSING", scope, counting.attempts.get(), arguments.resultFile(), "");
            ExecutionOptions options = SchemaManagementToolCoordinator.buildExecutionOptions(settings, exception -> { throw new SchemaManagementException("schema command execution is forbidden", exception); });
            int before = counting.attempts.get();
            tool.getSchemaValidator(settings).doValidation(metadata, options, ContributableMatcher.ALL);
            if (counting.attempts.get() <= before) return Report.error("VALIDATION_DID_NOT_USE_DATABASE", scope, counting.attempts.get(), arguments.resultFile(), "");
            return Report.pass(scope, counting.attempts.get(), arguments.resultFile());
        } catch (Throwable throwable) {
            Status status = classify(throwable);
            String reason = status == Status.FAIL ? "SCHEMA_MISMATCH" : status == Status.BLOCKED ? "BLOCKED" : "VALIDATOR_ERROR";
            if (throwable instanceof IllegalStateException && throwable.getMessage() != null && throwable.getMessage().contains("mapping scope")) reason = "MAPPING_SCOPE_MISMATCH";
            return Report.of(status, reason, tryScope(), counting.attempts.get(), arguments.resultFile(), redact(detail(throwable), redactions));
        } finally {
            if (opened != null) opened.wipe();
            Arrays.fill(password, '\0');
            if (registry != null) StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    private static Metadata buildMetadata(StandardServiceRegistry registry, List<Class<?>> types) {
        MetadataSources sources = new MetadataSources(registry);
        types.forEach(sources::addAnnotatedClass);
        return sources.buildMetadata();
    }

    private static void assertEquivalent(Metadata metadata, List<Class<?>> types) {
        Set<String> expected = new TreeSet<>();
        for (Class<?> type : types) if (type.isAnnotationPresent(Entity.class)) expected.add(type.getName());
        if (expected.isEmpty()) throw new IllegalStateException("schema exporter mapping scope contained no entities");
        Set<String> actual = new TreeSet<>();
        for (PersistentClass binding : metadata.getEntityBindings()) actual.add(binding.getEntityName());
        if (!expected.equals(actual)) throw new IllegalStateException("Hibernate entity bindings do not match the schema exporter mapping scope");
        PersistentClass schedule = metadata.getEntityBinding("CS.back.domain.schedule.entity.EventSchedule");
        PersistentClass board = metadata.getEntityBinding("CS.back.domain.board.entity.Board");
        if (schedule == null || board == null) throw new IllegalStateException("required entity bindings are missing");
        if (!"event_schedule".equals(physical(schedule.getTable().getName())) || !"board".equals(physical(board.getTable().getName()))) throw new IllegalStateException("runtime table naming mismatch");
        boolean startTime = false;
        for (Column column : schedule.getTable().getColumns()) {
            String name = physical(column.getName());
            if ("startTime".equals(name)) throw new IllegalStateException("runtime column naming mismatch");
            if ("start_time".equals(name)) startTime = true;
        }
        if (!startTime) throw new IllegalStateException("runtime column naming mismatch");
    }

    private static String physical(String name) { return name == null ? "" : name.replace("`", ""); }

    static String fingerprintFor(List<Class<?>> types) {
        StringBuilder builder = new StringBuilder();
        for (Class<?> type : types) {
            builder.append(type.getName()).append('|');
            if (type.isAnnotationPresent(Entity.class)) builder.append('E');
            if (type.isAnnotationPresent(MappedSuperclass.class)) builder.append('M');
            if (type.isAnnotationPresent(Embeddable.class)) builder.append('B');
            builder.append('\n');
        }
        builder.append(QaE2eSchemaExporter.PHYSICAL_NAMING_STRATEGY).append('\n');
        builder.append(QaE2eSchemaExporter.IMPLICIT_NAMING_STRATEGY).append('\n');
        builder.append(QaE2eSchemaExporter.DIALECT).append('\n');
        builder.append(QaE2eSchemaExporter.HIBERNATE_VERSION).append('\n');
        return QaE2eSchemaExporter.sha256(builder.toString());
    }

    private static void checkMode(String mode) { if (!MODE.equals(mode)) throw new BlockedException("MODE_REJECTED"); }

    static void checkJdbcUrl(String url) {
        if (url == null || url.isBlank() || url.contains("@") || url.contains(" ") || url.contains("#") || url.contains("\\")) throw new BlockedException("JDBC_URL_REJECTED");
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.contains("booster_qa_e2e") || lower.contains("localhost") || lower.contains("127.0.0.1") || lower.contains("host.docker.internal")
                || lower.contains("amazonaws") || lower.contains("staging") || lower.contains("production") || lower.contains(".rds.")) throw new BlockedException("JDBC_URL_REJECTED");
        int queryAt = url.indexOf('?');
        String base = queryAt < 0 ? url : url.substring(0, queryAt);
        String query = queryAt < 0 ? "" : url.substring(queryAt + 1);
        if (!ALLOWED_JDBC_URL.equals(base)) throw new BlockedException("JDBC_URL_REJECTED");
        if (query.isEmpty()) return;
        if (query.contains(";") || query.contains("//") || query.contains("?")) throw new BlockedException("JDBC_URL_REJECTED");
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) throw new BlockedException("JDBC_URL_REJECTED");
            String key = pair.substring(0, eq);
            String value = pair.substring(eq + 1);
            if (!QUERY_KEYS.contains(key) || !value.matches("[A-Za-z0-9_./:+-]{1,64}")) throw new BlockedException("JDBC_URL_REJECTED");
            if (BOOLEAN_KEYS.contains(key) && !value.equals("true") && !value.equals("false")) throw new BlockedException("JDBC_URL_REJECTED");
        }
    }

    private static void checkResultFile(Path result, Path usernameFile, Path passwordFile) {
        if (!result.isAbsolute() || Files.isSymbolicLink(result)) throw new BlockedException("RESULT_FILE_REJECTED");
        Path normalized = result.toAbsolutePath().normalize();
        if (normalized.equals(usernameFile.toAbsolutePath().normalize()) || normalized.equals(passwordFile.toAbsolutePath().normalize())) throw new BlockedException("RESULT_FILE_REJECTED");
        Path parent = normalized.getParent();
        if (parent == null || !Files.isDirectory(parent)) throw new BlockedException("RESULT_FILE_REJECTED");
    }

    private static MappingScope tryScope() { try { return MappingScope.capture(); } catch (Exception exception) { return MappingScope.empty(); } }

    private static String detail(Throwable throwable) {
        StringBuilder builder = new StringBuilder();
        Throwable cursor = throwable;
        int depth = 0;
        while (cursor != null && depth < 6) {
            if (builder.length() > 0) builder.append(" | ");
            builder.append(cursor.getClass().getSimpleName());
            if (cursor.getMessage() != null) builder.append(": ").append(cursor.getMessage());
            cursor = cursor.getCause();
            depth++;
        }
        return builder.toString();
    }

    static String redact(String message, List<String> secrets) {
        String out = message == null ? "" : message;
        for (String secret : secrets) if (secret != null && secret.length() >= 8) out = out.replace(secret, "[redacted]");
        return out.length() > 500 ? out.substring(0, 500) : out;
    }

    enum Status { PASS, FAIL, BLOCKED, ERROR }

    static final class BlockedException extends RuntimeException {
        final String reason;
        BlockedException(String reason) { super(reason); this.reason = reason; }
    }

    record MetadataInspection(int mappingCount, int entityCount, int entityBindings, String fingerprint, int jdbcConnectionAttempts) { }

    record MappingScope(List<Class<?>> types, int entityCount, String fingerprint) {
        static MappingScope capture() throws IOException, ClassNotFoundException {
            List<Class<?>> types = mappingTypes();
            int entities = 0;
            for (Class<?> type : types) if (type.isAnnotationPresent(Entity.class)) entities++;
            return new MappingScope(types, entities, fingerprintFor(types));
        }
        static MappingScope empty() { return new MappingScope(List.of(), 0, ""); }
    }

    static final class LoadedSecret {
        private final String username;
        private char[] password;
        private LoadedSecret(String username, char[] password) { this.username = username; this.password = password; }
        static LoadedSecret read(Path usernameFile, Path passwordFile) {
            assertSecretFile(usernameFile);
            assertSecretFile(passwordFile);
            if (containsRoot(usernameFile.getFileName().toString()) || containsRoot(passwordFile.getFileName().toString())) throw new BlockedException("ROOT_FORBIDDEN");
            String username = readText(usernameFile);
            char[] password = readChars(passwordFile);
            try {
                if (containsRoot(username)) throw new BlockedException("ROOT_FORBIDDEN");
                if (!APP_USERNAME.equals(username)) throw new BlockedException("USERNAME_REJECTED");
                if (password.length == 0) throw new BlockedException("SECRET_EMPTY");
                String passwordText = new String(password);
                if (passwordText.equalsIgnoreCase("root") || passwordText.equals(username)) throw new BlockedException("ROOT_FORBIDDEN");
                return new LoadedSecret(username, password);
            } catch (RuntimeException exception) {
                Arrays.fill(password, '\0');
                throw exception;
            }
        }
        String username() { return username; }
        String password() { return password == null ? "" : new String(password); }
        char[] copyPassword() { return password == null ? new char[0] : Arrays.copyOf(password, password.length); }
        void wipe() { if (password != null) { Arrays.fill(password, '\0'); password = null; } }
        @Override public String toString() { return "LoadedSecret"; }
    }

    private static void assertSecretFile(Path path) {
        if (path == null) throw new BlockedException("SECRET_MISSING");
        if (!path.isAbsolute()) throw new BlockedException("SECRET_PATH_NOT_ABSOLUTE");
        if (Files.isSymbolicLink(path)) throw new BlockedException("SECRET_SYMLINK_FORBIDDEN");
        if (!Files.isRegularFile(path)) throw new BlockedException("SECRET_MISSING");
        try {
            long size = Files.size(path);
            if (size <= 0) throw new BlockedException("SECRET_EMPTY");
            if (size > 4096) throw new BlockedException("SECRET_TOO_LARGE");
            Set<java.nio.file.attribute.PosixFilePermission> permissions = Files.getPosixFilePermissions(path);
            Set<java.nio.file.attribute.PosixFilePermission> allowed = java.util.EnumSet.of(java.nio.file.attribute.PosixFilePermission.OWNER_READ, java.nio.file.attribute.PosixFilePermission.OWNER_WRITE);
            if (!permissions.contains(java.nio.file.attribute.PosixFilePermission.OWNER_READ) || !allowed.containsAll(permissions)) throw new BlockedException("SECRET_PERMISSIONS");
        } catch (IOException exception) { throw new BlockedException("SECRET_UNREADABLE"); }
    }

    private static boolean containsRoot(String value) { return value != null && value.toLowerCase(Locale.ROOT).contains("root"); }

    private static String readText(Path path) {
        char[] chars = readChars(path);
        try { return new String(chars); }
        finally { Arrays.fill(chars, '\0'); }
    }

    private static char[] readChars(Path path) {
        try {
            byte[] bytes = Files.readAllBytes(path);
            int end = bytes.length;
            if (end > 0 && bytes[end - 1] == '\n') end--;
            if (end > 0 && bytes[end - 1] == '\r') end--;
            for (int index = 0; index < end; index++) if (bytes[index] == '\n' || bytes[index] == '\r' || bytes[index] == 0) throw new BlockedException("SECRET_INVALID");
            return new String(bytes, 0, end, StandardCharsets.UTF_8).toCharArray();
        } catch (IOException exception) { throw new BlockedException("SECRET_UNREADABLE"); }
    }

    record Arguments(String mode, String jdbcUrl, Path usernameFile, Path passwordFile, Path resultFile) {
        static Arguments parse(String[] args) {
            String mode = null, jdbcUrl = null;
            Path usernameFile = null, passwordFile = null, resultFile = null;
            for (int index = 0; index < args.length; index++) {
                String arg = args[index];
                if (arg.equals("--password") || arg.startsWith("--password=")) throw new BlockedException("PASSWORD_ARGUMENT_FORBIDDEN");
                if (arg.equals("--username") || arg.startsWith("--username=") || arg.equals("--user") || arg.startsWith("--user=")) throw new BlockedException("USERNAME_ARGUMENT_FORBIDDEN");
                String value = switch (arg) {
                    case "--mode", "--jdbc-url", "--username-file", "--password-file", "--result-file" -> ++index < args.length ? args[index] : null;
                    default -> throw new BlockedException("ARGUMENT_REJECTED");
                };
                if (value == null || value.startsWith("--")) throw new BlockedException("ARGUMENT_REJECTED");
                switch (arg) {
                    case "--mode" -> { if (mode != null) throw new BlockedException("ARGUMENT_REJECTED"); mode = value; }
                    case "--jdbc-url" -> { if (jdbcUrl != null) throw new BlockedException("ARGUMENT_REJECTED"); jdbcUrl = value; }
                    case "--username-file" -> { if (usernameFile != null) throw new BlockedException("ARGUMENT_REJECTED"); usernameFile = Path.of(value); }
                    case "--password-file" -> { if (passwordFile != null) throw new BlockedException("ARGUMENT_REJECTED"); passwordFile = Path.of(value); }
                    case "--result-file" -> { if (resultFile != null) throw new BlockedException("ARGUMENT_REJECTED"); resultFile = Path.of(value); }
                    default -> throw new BlockedException("ARGUMENT_REJECTED");
                }
            }
            if (mode == null || jdbcUrl == null || usernameFile == null || passwordFile == null) throw new BlockedException("ARGUMENT_REJECTED");
            return new Arguments(mode, jdbcUrl, usernameFile, passwordFile, resultFile);
        }
    }

    static final class Report {
        final Status status;
        final String reason;
        final boolean databaseValidated;
        final int mappingCount;
        final int entityCount;
        final String fingerprint;
        final int jdbcConnectionAttempts;
        final Path resultFile;
        final String detail;

        private Report(Status status, String reason, boolean databaseValidated, MappingScope scope, int jdbcConnectionAttempts, Path resultFile, String detail) {
            this.status = status;
            this.reason = reason;
            this.databaseValidated = databaseValidated;
            this.mappingCount = scope.types().size();
            this.entityCount = scope.entityCount();
            this.fingerprint = scope.fingerprint();
            this.jdbcConnectionAttempts = jdbcConnectionAttempts;
            this.resultFile = resultFile;
            this.detail = detail == null ? "" : detail;
        }

        static Report pass(MappingScope scope, int attempts, Path resultFile) { return new Report(Status.PASS, "SCHEMA_VALID", true, scope, attempts, resultFile, ""); }
        static Report blocked(String reason, MappingScope scope, Path resultFile) { return new Report(Status.BLOCKED, reason, false, scope, 0, resultFile, ""); }
        static Report error(String reason, MappingScope scope, int attempts, Path resultFile, String detail) { return new Report(Status.ERROR, reason, false, scope, attempts, resultFile, detail); }
        static Report of(Status status, String reason, MappingScope scope, int attempts, Path resultFile, String detail) { return new Report(status, reason, false, scope, attempts, resultFile, detail); }
        Status status() { return status; }
        String reason() { return reason; }
        boolean databaseValidated() { return databaseValidated; }
        int jdbcConnectionAttempts() { return jdbcConnectionAttempts; }
        Path resultFile() { return resultFile; }
        int exitCode() { return switch (status) { case PASS -> EXIT_PASS; case FAIL -> EXIT_FAIL; case BLOCKED -> EXIT_BLOCKED; case ERROR -> EXIT_ERROR; }; }
        String toJson() {
            return "{\n" +
                    "  \"schemaVersion\": 1,\n" +
                    "  \"tool\": \"qa-mutation-schema-validator/1\",\n" +
                    "  \"status\": \"" + status.name() + "\",\n" +
                    "  \"reason\": \"" + json(reason) + "\",\n" +
                    "  \"exitCode\": " + exitCode() + ",\n" +
                    "  \"database\": \"" + ALLOWED_DATABASE + "\",\n" +
                    "  \"databaseValidated\": " + databaseValidated + ",\n" +
                    "  \"dialect\": \"" + json(QaE2eSchemaExporter.DIALECT) + "\",\n" +
                    "  \"hibernateVersion\": \"" + json(QaE2eSchemaExporter.HIBERNATE_VERSION) + "\",\n" +
                    "  \"physicalNamingStrategy\": \"" + json(QaE2eSchemaExporter.PHYSICAL_NAMING_STRATEGY) + "\",\n" +
                    "  \"implicitNamingStrategy\": \"" + json(QaE2eSchemaExporter.IMPLICIT_NAMING_STRATEGY) + "\",\n" +
                    "  \"mappingFingerprintSha256\": \"" + json(fingerprint) + "\",\n" +
                    "  \"mappingCount\": " + mappingCount + ",\n" +
                    "  \"entityCount\": " + entityCount + ",\n" +
                    "  \"jdbcConnectionAttempts\": " + jdbcConnectionAttempts + ",\n" +
                    "  \"applicationRuntimeStarted\": false,\n" +
                    "  \"credentialsRecorded\": false,\n" +
                    "  \"jdbcReadOnlyRequested\": true,\n" +
                    "  \"serverWriteLockAssumed\": false,\n" +
                    "  \"ddlDatabaseAction\": \"none\",\n" +
                    "  \"ddlScriptsAction\": \"none\",\n" +
                    "  \"hbm2ddlAuto\": \"none\",\n" +
                    "  \"detail\": \"" + json(detail) + "\"\n" +
                    "}\n";
        }
        @Override public String toString() { return status.name() + ":" + reason; }
        private static String json(String value) { return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r"); }
    }

    static final class CountingConnectionProvider implements ConnectionProvider, Wrapped {
        private final ConnectionProvider delegate;
        final AtomicInteger attempts = new AtomicInteger();
        CountingConnectionProvider(ConnectionProvider delegate) { this.delegate = delegate; }
        @Override public Connection getConnection() throws SQLException { attempts.incrementAndGet(); return delegate.getConnection(); }
        @Override public void closeConnection(Connection connection) throws SQLException { delegate.closeConnection(connection); }
        @Override public boolean supportsAggressiveRelease() { return false; }
        @Override public boolean isUnwrappableAs(Class<?> type) { return type.isInstance(this); }
        @Override public <T> T unwrap(Class<T> type) { if (isUnwrappableAs(type)) return type.cast(this); throw new IllegalArgumentException("unwrap is forbidden"); }
        @Override public String toString() { return "QaMutationCountingConnectionProvider"; }
    }
}
