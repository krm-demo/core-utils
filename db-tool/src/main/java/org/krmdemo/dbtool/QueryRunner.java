package org.krmdemo.dbtool;

import java.sql.Clob;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runs one SQL statement and reads its result into a {@link QueryResult}.
 */
public final class QueryRunner {

    /** the first words of the statements that only read; anything else is refused (some drivers ignore read-only) */
    static final java.util.Set<String> READING = java.util.Set.of(
        "SELECT", "WITH", "VALUES", "TABLE", "SHOW", "EXPLAIN", "DESCRIBE", "DESC");

    private QueryRunner() {
    }

    /**
     * @param sql a statement
     * @return its first word in upper case, after blanks and SQL comments ({@code --} and block comments)
     */
    static String firstWord(String sql) {
        String rest = sql;
        while (true) {
            rest = rest.stripLeading();
            if (rest.startsWith("--")) {
                int eol = rest.indexOf('\n');
                rest = eol < 0 ? "" : rest.substring(eol + 1);
            } else if (rest.startsWith("/*")) {
                int end = rest.indexOf("*/");
                rest = end < 0 ? "" : rest.substring(end + 2);
            } else if (rest.startsWith("(")) {
                rest = rest.substring(1);
            } else {
                break;
            }
        }
        int i = 0;
        while (i < rest.length() && Character.isLetter(rest.charAt(i))) {
            i++;
        }
        return rest.substring(0, i).toUpperCase(java.util.Locale.ROOT);
    }

    /**
     * @param sql a statement
     * @throws SQLException with the state 25006 (read-only) when the statement does not start like one that reads
     */
    static void checkReading(String sql) throws SQLException {
        String word = firstWord(sql);
        if (!READING.contains(word)) {
            throw new SQLException("only statements that read are run, like SELECT, WITH, SHOW or EXPLAIN, not "
                + (word.isEmpty() ? "an empty statement" : word), "25006");
        }
    }

    /**
     * @param connection an open connection
     * @param sql        one statement
     * @param maxRows    the most rows to read; the result says when there were more
     * @return the result; a statement without rows gives one column {@code updated} with the count
     * @throws SQLException when the statement does not only read (see {@link #READING}), or the database refuses it
     */
    public static QueryResult run(Connection connection, String sql, int maxRows) throws SQLException {
        return run(connection, sql, maxRows, 0, false);
    }

    /**
     * @param connection an open connection
     * @param sql        one statement
     * @param maxRows    the most rows to read; the result says when there were more
     * @param timeout    the longest the statement may run, in seconds; 0 for no limit
     * @param write      {@code true} to run statements that change data too, on a connection that can write
     * @return the result; a statement without rows gives one column {@code updated} with the count
     * @throws SQLException when the statement does not only read (and {@code write} is off), runs too long,
     *                      or the database refuses it
     */
    public static QueryResult run(Connection connection, String sql, int maxRows, int timeout, boolean write) throws SQLException {
        if (!write) {
            checkReading(sql);
        }
        try {
            connection.setReadOnly(!write);
        } catch (SQLException ex) {
            // SQLite, for one, takes the flag only when the connection is made: the check of the statement still holds
        }
        if (!write) {
            // in a transaction that is always rolled back: the driver of PostgreSQL makes a connection read-only
            // only inside a transaction, and a reading statement may still change data (WITH ... DELETE, a function)
            connection.setAutoCommit(false);
        }
        try {
            return execute(connection, sql, maxRows, timeout);
        } finally {
            if (!write) {
                connection.rollback();
            }
        }
    }

    private static QueryResult execute(Connection connection, String sql, int maxRows, int timeout) throws SQLException {
        long start = System.nanoTime();
        try (Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(timeout);
            statement.setMaxRows(maxRows + 1);   // one more, to know that there were more
            if (!statement.execute(sql)) {
                List<Object> row = List.of(statement.getUpdateCount());
                return new QueryResult(List.of(new QueryResult.Column("updated", "INTEGER", java.sql.Types.INTEGER)),
                    List.of(row), false, (System.nanoTime() - start) / 1_000_000);
            }
            try (ResultSet rs = statement.getResultSet()) {
                ResultSetMetaData meta = rs.getMetaData();
                List<QueryResult.Column> columns = new ArrayList<>();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    columns.add(new QueryResult.Column(meta.getColumnLabel(i), meta.getColumnTypeName(i), meta.getColumnType(i)));
                }
                List<List<Object>> rows = new ArrayList<>();
                boolean truncated = false;
                while (rs.next()) {
                    if (rows.size() == maxRows) {
                        truncated = true;
                        break;
                    }
                    List<Object> row = new ArrayList<>(columns.size());
                    for (int i = 1; i <= columns.size(); i++) {
                        row.add(value(read(rs, i, columns.get(i - 1).typeName())));
                    }
                    rows.add(row);
                }
                return new QueryResult(List.copyOf(columns), rows, truncated, (System.nanoTime() - start) / 1_000_000);
            }
        }
    }

    /**
     * Reads one value. PostgreSQL gives a {@code timestamptz} as a {@link Timestamp} in the local time zone of the JVM;
     * read as an {@link OffsetDateTime} it keeps the instant and shows its offset (UTC).
     */
    static Object read(ResultSet rs, int i, String typeName) throws SQLException {
        if ("timestamptz".equalsIgnoreCase(typeName)) {
            return rs.getObject(i, OffsetDateTime.class);
        }
        return rs.getObject(i);
    }

    /**
     * The JDBC types turned into plain Java values that JSON, YAML and the table show well. A type of the driver
     * (PostgreSQL {@code jsonb}, {@code interval}, {@code inet} ...) becomes its text.
     */
    static Object value(Object value) throws SQLException {
        return switch (value) {
            case null -> null;
            case Timestamp ts -> ts.toLocalDateTime();
            case java.sql.Date date -> date.toLocalDate();
            case Time time -> time.toLocalTime();
            case Clob clob -> clob.getSubString(1, (int) Math.min(clob.length(), Integer.MAX_VALUE));
            case byte[] bytes -> "0x" + HexFormat.of().formatHex(bytes);
            case java.sql.Array array -> elements(array.getArray());
            case Object[] items -> elements(items);
            case Number n -> n;
            case CharSequence text -> text.toString();
            case Boolean b -> b;
            case Character c -> c.toString();
            case TemporalAccessor time -> time;
            case UUID uuid -> uuid;
            case List<?> list -> list;
            case Map<?, ?> map -> map;
            default -> value.toString();
        };
    }

    private static List<Object> elements(Object array) throws SQLException {
        if (!(array instanceof Object[] items)) {
            return List.of(String.valueOf(array));
        }
        List<Object> list = new ArrayList<>(items.length);
        for (Object item : items) {
            list.add(value(item));
        }
        return Collections.unmodifiableList(list);
    }
}
