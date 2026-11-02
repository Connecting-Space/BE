package CS.back.qa.schema;

import org.hibernate.engine.jdbc.connections.spi.ConnectionProvider;
import org.hibernate.service.spi.Wrapped;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * JDBC guard for the mutation schema validator.
 * Read-only mode is requested on every connection. It is not treated as a server-side write lock.
 * Statement execution rejects DDL and DML before the driver receives them.
 * Database metadata calls still use the driver, because schema extraction reads catalog metadata.
 */
final class QaMutationJdbcGuard {
    private QaMutationJdbcGuard() { }

    static SecretConnectionProvider open(String jdbcUrl, String username, char[] password) {
        return new SecretConnectionProvider(jdbcUrl, username, password);
    }

    static Connection wrap(Connection delegate) throws SQLException {
        delegate.setReadOnly(true);
        return guardedConnection(delegate);
    }

    static void rejectNonReadSql(String sql) throws SQLException {
        if (sql == null) throw new SQLException("empty SQL is forbidden");
        String withoutComments = sql.replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("(?m)--[^\\n]*", " ");
        String normalized = withoutComments.replaceAll("\\s+", " ").strip().replaceAll(";+\\s*$", "");
        if (normalized.isEmpty()) throw new SQLException("empty SQL is forbidden");
        if (normalized.indexOf(';') >= 0) throw new SQLException("multiple SQL statements are forbidden");
        String lower = normalized.toLowerCase(Locale.ROOT);
        if (lower.contains("into outfile") || lower.contains("into dumpfile") || lower.contains("load_file(")
                || lower.contains("for update") || lower.contains("lock in share mode") || lower.contains(" for share")) {
            throw new SQLException("locking or file SQL is forbidden");
        }
        boolean allowed = lower.startsWith("select ") || lower.startsWith("show ") || lower.startsWith("explain ")
                || lower.startsWith("set autocommit") || lower.startsWith("set session ") || lower.startsWith("set names ")
                || lower.startsWith("set character_set") || lower.startsWith("set time_zone") || lower.startsWith("set sql_mode")
                || lower.startsWith("set @@session.") || lower.startsWith("set @@time_zone");
        if (!allowed || lower.contains(" global ") || lower.startsWith("set global")) throw new SQLException("non-read SQL is forbidden");
    }

    static final class SecretConnectionProvider implements ConnectionProvider, Wrapped {
        private final String jdbcUrl;
        private final String username;
        private char[] password;
        final AtomicInteger connectionAttempts = new AtomicInteger();

        private SecretConnectionProvider(String jdbcUrl, String username, char[] password) {
            this.jdbcUrl = jdbcUrl;
            this.username = username;
            this.password = Arrays.copyOf(password, password.length);
        }

        @Override public Connection getConnection() throws SQLException {
            if (password == null) throw new SQLException("JDBC connection failed");
            connectionAttempts.incrementAndGet();
            String secret = new String(password);
            try {
                Connection connection = DriverManager.getConnection(jdbcUrl, username, secret);
                connection.setAutoCommit(true);
                return wrap(connection);
            } catch (SQLException exception) {
                throw new SQLException("JDBC connection failed");
            } finally {
                // The driver retains its own copy. This drops the temporary caller copy.
                secret = null;
            }
        }

        @Override public void closeConnection(Connection connection) throws SQLException { if (connection != null) connection.close(); }
        @Override public boolean supportsAggressiveRelease() { return false; }
        @Override public boolean isUnwrappableAs(Class<?> type) { return type.isInstance(this); }
        @Override public <T> T unwrap(Class<T> type) { if (isUnwrappableAs(type)) return type.cast(this); throw new IllegalArgumentException("unwrap is forbidden"); }
        void wipe() { if (password != null) { Arrays.fill(password, '\0'); password = null; } }
        @Override public String toString() { return "QaMutationSecretConnectionProvider"; }
    }

    private static Connection guardedConnection(Connection delegate) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] {Connection.class}, (proxy, method, args) -> {
            String name = method.getName();
            if (name.equals("toString")) return "QaMutationReadOnlyConnection";
            if (name.equals("hashCode")) return System.identityHashCode(proxy);
            if (name.equals("equals")) return proxy == (args == null ? null : args[0]);
            if (name.equals("unwrap")) return rejectUnwrap(proxy, args);
            if (name.equals("isWrapperFor")) return args != null && ((Class<?>) args[0]).isInstance(proxy);
            if (name.equals("setReadOnly")) {
                if (args != null && Boolean.TRUE.equals(args[0])) return invoke(delegate, method, args);
                throw new SQLException("disabling JDBC read-only is forbidden");
            }
            if (name.equals("setCatalog") || name.equals("setSchema")) {
                Object value = args == null || args.length == 0 ? null : args[0];
                if (value != null && !"booster_qa_mutation".equals(value)) throw new SQLException("changing catalog or schema is forbidden");
                return invoke(delegate, method, args);
            }
            if (name.equals("prepareCall")) throw new SQLException("stored procedures are forbidden");
            if (name.startsWith("prepareStatement")) {
                if (args == null || !(args[0] instanceof String sql)) throw new SQLException("prepared SQL is forbidden");
                rejectNonReadSql(sql);
                Object created = invoke(delegate, method, args);
                return created instanceof Statement statement ? guardedStatement(statement, true) : created;
            }
            if (name.equals("createStatement")) {
                Object created = invoke(delegate, method, args);
                return created instanceof Statement statement ? guardedStatement(statement, false) : created;
            }
            return invoke(delegate, method, args);
        });
    }

    private static Statement guardedStatement(Statement delegate, boolean prepared) {
        Class<?> type = delegate instanceof PreparedStatement ? PreparedStatement.class : Statement.class;
        return (Statement) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            String name = method.getName();
            if (name.equals("toString")) return "QaMutationReadOnlyStatement";
            if (name.equals("hashCode")) return System.identityHashCode(proxy);
            if (name.equals("equals")) return proxy == (args == null ? null : args[0]);
            if (name.equals("unwrap")) return rejectUnwrap(proxy, args);
            if (name.equals("isWrapperFor")) return args != null && ((Class<?>) args[0]).isInstance(proxy);
            if (name.equals("getConnection")) throw new SQLException("raw connection access is forbidden");
            if (name.contains("Update") || name.contains("Batch")) throw new SQLException("statement mutation is forbidden");
            if (!prepared && args != null && args.length > 0 && args[0] instanceof String sql && (name.equals("execute") || name.equals("executeQuery"))) rejectNonReadSql(sql);
            return invoke(delegate, method, args);
        });
    }

    private static Object rejectUnwrap(Object proxy, Object[] args) throws SQLException {
        if (args != null && args[0] instanceof Class<?> type && type.isInstance(proxy)) return proxy;
        throw new SQLException("unwrap is forbidden");
    }

    private static Object invoke(Object target, Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            if (cause != null) throw cause;
            throw exception;
        }
    }
}
