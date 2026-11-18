package br.com.yuriserrano.bootcampmanager.persistence;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;

import org.sqlite.SQLiteConfig;

/**
 * Creates configured JDBC connections to a SQLite database file.
 */
public final class SqliteConnectionFactory {

    private final String jdbcUrl;

    /**
     * Creates a connection factory for the specified database file.
     *
     * @param databasePath the database file path
     * @throws NullPointerException if databasePath is null
     */
    public SqliteConnectionFactory(Path databasePath) {
        Objects.requireNonNull(databasePath, "Database path cannot be null");

        this.jdbcUrl = "jdbc:sqlite:"
                + databasePath.toAbsolutePath().normalize();

    }

    /**
     * Opens a database connection with foreign key enforcement enabled.
     *
     * @return a configured JDBC connection
     * @throws SQLException if the connection cannot be opened
     */
    public Connection openConnection() throws SQLException {
        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);

        return DriverManager.getConnection(
                jdbcUrl, config.toProperties());
    }

}
