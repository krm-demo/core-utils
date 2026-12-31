package org.krmdemo.pgtool;

import org.krmdemo.dbtool.DbTool;
import org.krmdemo.dbtool.Profile;

/**
 * {@code pg-tool} (#322): the commands of db-tool with the PostgreSQL driver alone, for PostgreSQL and the databases
 * that speak its protocol. Another JDBC URL or {@code --driver-jar} gives an error that names db-tool.
 */
public final class PgTool {

    private PgTool() {
    }

    /**
     * @param args the command line, as that of db-tool
     */
    public static void main(String... args) {
        DbTool.run(Profile.PG_TOOL, args);
    }
}
