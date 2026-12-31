package org.krmdemo.dbtool;

import java.sql.SQLException;

/**
 * What {@code db-tool} says when something goes wrong: one line of what happened and, when it can, a hint.
 */
final class Errors {

    private Errors() {
    }

    static String message(Throwable ex) {
        if (ex instanceof SQLException sql && sql.getMessage() != null && sql.getMessage().startsWith("No suitable driver")) {
            return "no JDBC driver for this URL";
        }
        String message = ex.getMessage();
        return message == null || message.isBlank() ? ex.getClass().getSimpleName() : message.lines().findFirst().orElse(message);
    }

    static String hint(Throwable ex) {
        return hint(ex, "db-tool");
    }

    static String hint(Throwable ex, String tool) {
        if (!(ex instanceof SQLException sql)) {
            return null;
        }
        String message = String.valueOf(sql.getMessage());
        if (message.startsWith("No suitable driver")) {
            return "db-tool has the drivers of PostgreSQL and H2; for another database add its jar with --driver-jar"
                + " (db-tool query --help lists the URLs)";
        }
        String state = String.valueOf(sql.getSQLState());
        if (state.startsWith("42")) {
            return "the database did not accept the statement: check the names of the tables and columns";
        }
        if (state.startsWith("28")) {
            return "the user or the password is wrong; the password comes from $DB_TOOL_PASSWORD, --password-env,"
                + " --password-prompt or ~/.pgpass";
        }
        if (state.equals("57014") || message.toLowerCase(java.util.Locale.ROOT).contains("timeout")
                || message.toLowerCase(java.util.Locale.ROOT).contains("cancel")) {
            return "the statement ran longer than --timeout (30 seconds by default)";
        }
        if (state.startsWith("08")) {
            return "the database cannot be reached: check the host, the port and the network (a tunnel?)";
        }
        if (state.startsWith("25")) {
            return tool + " only reads by default; --write runs statements that change data";
        }
        return null;
    }
}
