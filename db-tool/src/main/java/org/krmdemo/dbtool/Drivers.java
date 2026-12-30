package org.krmdemo.dbtool;

import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.ServiceLoader;

/**
 * Opens a connection: with the drivers that come with db-tool (H2 and PostgreSQL), or with a driver from a jar
 * that the user points to ({@code --driver-jar}), found the way JDBC finds drivers ({@code META-INF/services}).
 */
final class Drivers {

    /** the JDBC URLs of the common databases, and the driver jar of each (the help of query shows the same) */
    static final List<String> URLS = List.of(
        "PostgreSQL  jdbc:postgresql://host:5432/database        included",
        "H2          jdbc:h2:mem:  or  jdbc:h2:./file            included",
        "MySQL       jdbc:mysql://host:3306/database             mysql-connector-j",
        "MariaDB     jdbc:mariadb://host:3306/database           mariadb-java-client",
        "SQL Server  jdbc:sqlserver://host:1433;databaseName=db  mssql-jdbc",
        "Oracle      jdbc:oracle:thin:@//host:1521/service       ojdbc11",
        "SQLite      jdbc:sqlite:file.db                         sqlite-jdbc",
        "DuckDB      jdbc:duckdb:file.duckdb                     duckdb_jdbc");

    private Drivers() {
    }

    /**
     * @param url   the JDBC URL
     * @param props the user and the password
     * @param jars  jars with more drivers (may be empty)
     * @return an open connection
     * @throws SQLException when no driver takes the URL, or the database refuses the connection
     */
    static Connection connect(String url, Properties props, List<Path> jars) throws SQLException {
        if (!jars.isEmpty()) {
            List<URL> urls = new ArrayList<>();
            for (Path jar : jars) {
                if (!Files.isRegularFile(jar)) {
                    throw new IllegalArgumentException("no driver jar " + jar);
                }
                try {
                    urls.add(jar.toUri().toURL());
                } catch (MalformedURLException ex) {
                    throw new IllegalArgumentException("not a path of a jar: " + jar, ex);
                }
            }
            // DriverManager takes only drivers of the caller's class loader, so the drivers of the jars are asked here
            URLClassLoader loader = new URLClassLoader(urls.toArray(URL[]::new), Drivers.class.getClassLoader());
            for (Driver driver : ServiceLoader.load(Driver.class, loader)) {
                if (driver.getClass().getClassLoader() == loader && driver.acceptsURL(url)) {
                    Connection connection = driver.connect(url, props);
                    if (connection != null) {
                        return connection;
                    }
                }
            }
        }
        return DriverManager.getConnection(url, props);
    }
}
