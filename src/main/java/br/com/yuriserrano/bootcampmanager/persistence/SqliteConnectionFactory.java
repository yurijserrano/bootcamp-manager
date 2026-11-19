package br.com.yuriserrano.bootcampmanager.persistence;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

import javax.sql.DataSource;

import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

/**
 * Creates configured JDBC connections to a SQLite database file.
 */
public final class SqliteConnectionFactory {

    private final SQLiteDataSource dataSource;

    /**
     * Creates a connection factory for the specified database file.
     *
     * @param databasePath the database file path
     * @throws NullPointerException if databasePath is null
     */
    public SqliteConnectionFactory(Path databasePath) {
        Objects.requireNonNull(databasePath, "Database path cannot be null");

        String jdbcUrl = "jdbc:sqlite:"
                + databasePath.toAbsolutePath().normalize();

        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);

        this.dataSource = new SQLiteDataSource(config);
        this.dataSource.setUrl(jdbcUrl);
    }

    /**
     * Opens a configured database connection.
     *
     * @return a JDBC connection
     * @throws SQLException if the connection cannot be opened
     */
    public Connection openConnection() throws SQLException {
        return dataSource.getConnection();

    }

    /**
     * Returns the configured data source.
     *
     * @return the SQLite data source
     */
    DataSource dataSource() {
        return dataSource;
    }
}
