package CS.back.qa.schema;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy;
import org.hibernate.boot.model.naming.ImplicitNamingStrategyJpaCompliantImpl;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.JdbcSettings;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.engine.jdbc.connections.spi.ConnectionProvider;
import org.hibernate.service.spi.Wrapped;
import org.hibernate.tool.schema.SourceType;
import org.hibernate.tool.schema.TargetType;
import org.hibernate.tool.schema.spi.ContributableMatcher;
import org.hibernate.tool.schema.spi.ExecutionOptions;
import org.hibernate.tool.schema.spi.SchemaManagementTool;
import org.hibernate.tool.schema.spi.SchemaManagementToolCoordinator;
import org.hibernate.tool.schema.spi.ScriptTargetOutput;
import org.hibernate.tool.schema.spi.SourceDescriptor;
import org.hibernate.tool.schema.spi.TargetDescriptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Spring, DataSource 및 JDBC metadata 없이 classpath의 실제 JPA mapping에서 create-only DDL을 만든다.
 * 연결 시도는 NoJdbcConnectionProvider가 즉시 실패시키며 artifact에 횟수를 기록한다.
 */
public final class QaE2eSchemaExporter {
    static final String DIALECT = "org.hibernate.dialect.MySQLDialect";
    static final String HIBERNATE_VERSION = "6.6.33.Final";
    static final String DATABASE = "booster_qa_e2e";
    static final String PHYSICAL_NAMING_STRATEGY = CamelCaseToUnderscoresNamingStrategy.class.getName();
    static final String IMPLICIT_NAMING_STRATEGY = ImplicitNamingStrategyJpaCompliantImpl.class.getName();
    private QaE2eSchemaExporter() { }

    public static void main(String[] args) throws Exception {
        Path output = args.length == 1 ? Path.of(args[0]).toAbsolutePath().normalize() : Path.of("build/qa-e2e-schema").toAbsolutePath().normalize();
        if (args.length > 1) throw new IllegalArgumentException("usage: QaE2eSchemaExporter [output-directory]");
        Files.createDirectories(output);
        Path sql = output.resolve("qa-e2e-schema.sql");
        Path manifest = output.resolve("schema-artifact.json");
        export(output, sql, manifest);
    }

    static ExportResult export(Path output, Path sql, Path manifest) throws Exception {
        if (!sql.normalize().startsWith(output.normalize()) || !manifest.normalize().startsWith(output.normalize())) throw new IllegalArgumentException("output files must remain inside output directory");
        NoJdbcConnectionProvider connectionProvider = new NoJdbcConnectionProvider();
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put(JdbcSettings.DIALECT, DIALECT);
        // Spring Boot 3.x runtime defaults. Exporting without these caused Java entity
        // names such as Board to be emitted while runtime ddl-auto=validate expected board.
        settings.put(AvailableSettings.PHYSICAL_NAMING_STRATEGY, PHYSICAL_NAMING_STRATEGY);
        settings.put(AvailableSettings.IMPLICIT_NAMING_STRATEGY, IMPLICIT_NAMING_STRATEGY);
        settings.put(JdbcSettings.ALLOW_METADATA_ON_BOOT, false);
        settings.put(JdbcSettings.CONNECTION_PROVIDER, connectionProvider);
        settings.put("jakarta.persistence.schema-generation.database.action", "none");
        settings.put("jakarta.persistence.schema-generation.scripts.action", "create");
        settings.put("jakarta.persistence.schema-generation.scripts.create-target", sql.toString());
        settings.put("jakarta.persistence.schema-generation.create-source", "metadata");
        settings.put("hibernate.hbm2ddl.delimiter", ";");
        settings.put("hibernate.hbm2ddl.scripts.create_append", false);
        settings.put("hibernate.hbm2ddl.import_files", "");
        settings.put("hibernate.hbm2ddl.skip_default_import_file", true);
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder().applySettings(settings).build();
        try {
            MetadataSources sources = new MetadataSources(registry);
            List<Class<?>> mappings = discoverMappings();
            mappings.forEach(sources::addAnnotatedClass);
            Metadata metadata = sources.buildMetadata();
            ExecutionOptions executionOptions = SchemaManagementToolCoordinator.buildExecutionOptions(settings, exception -> { throw new IllegalStateException("schema generation failed", exception); });
            SchemaManagementTool tool = registry.getService(SchemaManagementTool.class);
            tool.getSchemaCreator(settings).doCreation(metadata, executionOptions, ContributableMatcher.ALL,
                    new SourceDescriptor() { @Override public SourceType getSourceType() { return SourceType.METADATA; } @Override public org.hibernate.tool.schema.spi.ScriptSourceInput getScriptSourceInput() { return null; } },
                    new TargetDescriptor() { @Override public java.util.EnumSet<TargetType> getTargetTypes() { return java.util.EnumSet.of(TargetType.SCRIPT); } @Override public ScriptTargetOutput getScriptTargetOutput() { return new AtomicScriptOutput(sql); } });
            if (connectionProvider.connectionAttempts.get() != 0) throw new IllegalStateException("offline export attempted JDBC connection: " + connectionProvider.connectionAttempts.get());
            String ddl = Files.readString(sql, StandardCharsets.UTF_8);
            validateCreateOnlySql(ddl);
            validateColumnReferences(ddl);
            validateRuntimeIdentifierConventions(ddl);
            int tables = count(ddl, "create table");
            int indexes = count(ddl, "create index") + count(ddl, "create unique index");
            int foreignKeys = count(ddl, "foreign key");
            if (tables == 0) throw new IllegalStateException("Hibernate produced no CREATE TABLE statements");
            String sourceFingerprint = sourceFingerprint(Path.of("src/main/java"));
            String sqlFingerprint = sha256(ddl);
            String generatedAt = Instant.now().toString();
            String json = "{\n" +
                    "  \"schemaVersion\": 1,\n" +
                    "  \"status\": \"generated\",\n" +
                    "  \"database\": \"" + DATABASE + "\",\n" +
                    "  \"dialect\": \"" + DIALECT + "\",\n" +
                    "  \"hibernateVersion\": \"" + HIBERNATE_VERSION + "\",\n" +
                    "  \"sourceFingerprintSha256\": \"" + sourceFingerprint + "\",\n" +
                    "  \"sqlPath\": \"qa-e2e-schema.sql\",\n" +
                    "  \"sqlSha256\": \"" + sqlFingerprint + "\",\n" +
                    "  \"generatedAt\": \"" + generatedAt + "\",\n" +
                    "  \"generation\": {\"mode\": \"hibernate-jpa-script\", \"databaseAction\": \"none\", \"scriptsAction\": \"create\", \"physicalNamingStrategy\": \"" + PHYSICAL_NAMING_STRATEGY + "\", \"implicitNamingStrategy\": \"" + IMPLICIT_NAMING_STRATEGY + "\"},\n" +
                    "  \"generator\": {\"toolVersion\": \"qa-e2e-hibernate-exporter/1\", \"entityMappings\": " + mappings.size() + ", \"tableCount\": " + tables + ", \"indexCount\": " + indexes + ", \"foreignKeyCount\": " + foreignKeys + ", \"jdbcConnectionAttempts\": 0, \"externalRequests\": 0}\n" +
                    "}\n";
            Files.writeString(manifest, json, StandardCharsets.UTF_8);
            return new ExportResult(mappings.size(), tables, indexes, foreignKeys, sqlFingerprint, sourceFingerprint, connectionProvider.connectionAttempts.get());
        } finally { StandardServiceRegistryBuilder.destroy(registry); }
    }

    static List<Class<?>> discoverMappings() throws IOException, ClassNotFoundException {
        Path classes = Path.of(QaE2eSchemaExporter.class.getProtectionDomain().getCodeSource().getLocation().getPath()).toAbsolutePath().normalize();
        Path packageRoot = classes.resolve("CS/back");
        try (Stream<Path> files = Files.walk(packageRoot)) {
            return files.filter(path -> path.toString().endsWith(".class"))
                    .filter(path -> !path.getFileName().toString().contains("$"))
                    .map(path -> classes.relativize(path).toString().replace('/', '.').replace('\\', '.').replaceAll("\\.class$", ""))
                    .map(QaE2eSchemaExporter::loadClass)
                    .filter(type -> type.isAnnotationPresent(Entity.class) || type.isAnnotationPresent(MappedSuperclass.class) || type.isAnnotationPresent(Embeddable.class))
                    .sorted(Comparator.comparing(Class::getName)).toList();
        }
    }
    private static Class<?> loadClass(String name) { try { return Class.forName(name, false, QaE2eSchemaExporter.class.getClassLoader()); } catch (ClassNotFoundException exception) { throw new IllegalStateException(exception); } }
    static void validateCreateOnlySql(String ddl) {
        String normalized = ddl.replaceAll("(?m)--.*$", "").toLowerCase();
        if (normalized.matches("(?s).*\\b(drop|truncate)\\s+(database|schema|table)\\b.*") || normalized.matches("(?s).*\\b(create|alter)\\s+database\\b.*") || normalized.matches("(?s).*\\b(load\\s+data|into\\s+outfile|federated)\\b.*")) throw new IllegalStateException("unsafe statement in create-only DDL");
        for (String statement : normalized.split(";")) {
            String trimmed = statement.trim();
            if (trimmed.isEmpty()) continue;
            boolean allowed = trimmed.startsWith("create table ") || trimmed.startsWith("create index ") || trimmed.startsWith("create unique index ") || (trimmed.startsWith("alter table ") && trimmed.contains(" add constraint "));
            if (!allowed) throw new IllegalStateException("unsupported schema export statement");
        }
        if (!normalized.contains("create table")) throw new IllegalStateException("DDL does not contain CREATE TABLE");
    }
    /** Ensures generated indexes and foreign keys reference columns emitted by the same DDL. */
    static void validateColumnReferences(String ddl) {
        Map<String, Set<String>> columnsByTable = new HashMap<>();
        Matcher tables = Pattern.compile("(?is)create\\s+table\\s+([`\\w]+)\\s*\\((.*?)\\)\\s*engine=").matcher(ddl);
        while (tables.find()) {
            String table = identifier(tables.group(1));
            Set<String> columns = new HashSet<>();
            for (String definition : splitTopLevel(tables.group(2))) {
                String trimmed = definition.trim();
                String lower = trimmed.toLowerCase();
                if (lower.startsWith("primary key") || lower.startsWith("unique ") || lower.startsWith("constraint ") || lower.startsWith("foreign key") || lower.startsWith("check ")) continue;
                Matcher column = Pattern.compile("^([`\\w]+)\\s+").matcher(trimmed);
                if (column.find()) columns.add(identifier(column.group(1)));
            }
            if (columns.isEmpty()) throw new IllegalStateException("generated table has no columns: " + table);
            columnsByTable.put(table, columns);
        }
        if (columnsByTable.isEmpty()) throw new IllegalStateException("generated DDL has no parseable CREATE TABLE statements");
        Matcher indexes = Pattern.compile("(?is)create\\s+(?:unique\\s+)?index\\s+[`\\w]+\\s+on\\s+([`\\w]+)\\s*\\((.*?)\\)").matcher(ddl);
        while (indexes.find()) validateColumns(columnsByTable, identifier(indexes.group(1)), indexes.group(2), "index");
        Matcher foreignKeys = Pattern.compile("(?is)alter\\s+table\\s+([`\\w]+)\\s+add\\s+constraint\\s+[`\\w]+\\s+foreign\\s+key\\s*\\((.*?)\\)\\s+references\\s+([`\\w]+)\\s*\\((.*?)\\)").matcher(ddl);
        while (foreignKeys.find()) {
            validateColumns(columnsByTable, identifier(foreignKeys.group(1)), foreignKeys.group(2), "foreign key");
            validateColumns(columnsByTable, identifier(foreignKeys.group(3)), foreignKeys.group(4), "foreign key reference");
        }
    }
    /** MySQL on Linux treats table-name case distinctly; runtime Spring naming emits lowercase snake_case. */
    static void validateRuntimeIdentifierConventions(String ddl) {
        Matcher tables = Pattern.compile("(?is)create\\s+table\\s+([`\\w]+)\\s*\\((.*?)\\)\\s*engine=").matcher(ddl);
        while (tables.find()) {
            String table = identifier(tables.group(1));
            requireRuntimeIdentifier(table, "table");
            for (String definition : splitTopLevel(tables.group(2))) {
                String trimmed = definition.trim();
                String lower = trimmed.toLowerCase();
                if (lower.startsWith("primary key") || lower.startsWith("unique ") || lower.startsWith("constraint ") || lower.startsWith("foreign key") || lower.startsWith("check ")) continue;
                Matcher column = Pattern.compile("^([`\\w]+)\\s+").matcher(trimmed);
                if (column.find()) requireRuntimeIdentifier(identifier(column.group(1)), "column");
            }
        }
    }
    private static void requireRuntimeIdentifier(String identifier, String kind) {
        if (!identifier.matches("[a-z][a-z0-9_]*")) throw new IllegalStateException("runtime naming strategy mismatch for " + kind + ": " + identifier);
    }
    private static void validateColumns(Map<String, Set<String>> columnsByTable, String table, String list, String kind) {
        Set<String> available = columnsByTable.get(table);
        if (available == null) throw new IllegalStateException(kind + " references unknown table: " + table);
        for (String candidate : list.split(",")) {
            String column = identifier(candidate.trim().replaceAll("\\s+(asc|desc)$", ""));
            if (!available.contains(column)) throw new IllegalStateException(kind + " references missing column " + table + "." + column);
        }
    }
    private static String identifier(String value) { return value.replace("`", "").trim(); }
    private static List<String> splitTopLevel(String value) {
        List<String> result = new java.util.ArrayList<>(); int depth = 0; int start = 0;
        for (int index = 0; index < value.length(); index++) {
            char current = value.charAt(index);
            if (current == '(') depth++;
            else if (current == ')') depth--;
            else if (current == ',' && depth == 0) { result.add(value.substring(start, index)); start = index + 1; }
        }
        result.add(value.substring(start));
        return result;
    }
    static int count(String ddl, String needle) { String lower = ddl.toLowerCase(); int count = 0, at = 0; while ((at = lower.indexOf(needle, at)) >= 0) { count++; at += needle.length(); } return count; }
    static String sourceFingerprint(Path sourceRoot) throws IOException { try { MessageDigest digest = MessageDigest.getInstance("SHA-256"); try (Stream<Path> paths = Files.walk(sourceRoot)) { for (Path path : paths.filter(p -> p.toString().endsWith(".java")).sorted().toList()) { digest.update(sourceRoot.relativize(path).toString().replace('\\', '/').getBytes(StandardCharsets.UTF_8)); digest.update((byte) 0); digest.update(Files.readAllBytes(path)); digest.update((byte) 0); } } return java.util.HexFormat.of().formatHex(digest.digest()); } catch (NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); } }
    static String sha256(String value) { try { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); } catch (NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); } }
    record ExportResult(int entityMappings, int tables, int indexes, int foreignKeys, String sqlSha256, String sourceSha256, int jdbcConnectionAttempts) { }
    static final class AtomicScriptOutput implements ScriptTargetOutput {
        private final Path target; private final StringBuilder statements = new StringBuilder();
        AtomicScriptOutput(Path target) { this.target = target; }
        @Override public void prepare() { statements.setLength(0); }
        @Override public void accept(String command) { statements.append(command).append(';').append(System.lineSeparator()); }
        @Override public void release() { try { Files.writeString(target, statements.toString(), StandardCharsets.UTF_8); } catch (IOException exception) { throw new IllegalStateException("cannot write schema script", exception); } }
    }
    static final class NoJdbcConnectionProvider implements ConnectionProvider, Wrapped {
        final AtomicInteger connectionAttempts = new AtomicInteger();
        @Override public Connection getConnection() throws SQLException { connectionAttempts.incrementAndGet(); throw new SQLException("QA schema export forbids JDBC connections"); }
        @Override public void closeConnection(Connection connection) { }
        @Override public boolean supportsAggressiveRelease() { return false; }
        @Override public boolean isUnwrappableAs(Class<?> type) { return type.isAssignableFrom(getClass()); }
        @Override public <T> T unwrap(Class<T> type) { if (isUnwrappableAs(type)) return type.cast(this); throw new IllegalArgumentException("not unwrappable: " + type); }
    }
}
