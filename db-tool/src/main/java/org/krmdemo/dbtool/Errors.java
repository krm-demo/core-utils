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
        if (!(ex instanceof SQLException sql)) {
            return null;
        }
        String message = String.valueOf(sql.getMessage());
        if (message.startsWith("No suitable driver")) {
            return "db-tool has the drivers of H2 (jdbc:h2:...) so far; check the start of the URL";
        }
        String state = String.valueOf(sql.getSQLState());
        if (state.startsWith("42")) {
            return "the database did not accept the statement: check the names of the tables and columns";
        }
        if (state.startsWith("28")) {
            return "the user or the password is wrong; the password comes from $DB_TOOL_PASSWORD or --password-env";
        }
        if (state.startsWith("08")) {
            return "the database cannot be reached: check the host, the port and the network (a tunnel?)";
        }
        if (state.startsWith("25")) {
            return "the connection is read-only: db-tool runs no statements that change data";
        }
        return null;
    }
}
