package br.com.yuriserrano.bootcampmanager.persistence;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

import javax.sql.DataSource;

import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

/**
 * Creates configured JDBC connections to a SQLite database file.
 */
public final class SqliteConnectionFactory {

    private final SQLiteDataSource dataSource;
    private final SQLiteDataSource immediateDataSource;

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
        this.dataSource.setTransactionMode("DEFERRED");

        SQLiteConfig immediateConfig = new SQLiteConfig();
        immediateConfig.enforceForeignKeys(true);

        this.immediateDataSource = new SQLiteDataSource(immediateConfig);
        this.immediateDataSource.setUrl(jdbcUrl);
        this.immediateDataSource.setTransactionMode("IMMEDIATE");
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
     * Opens a connection with an active DEFERRED transaction
     * intended for consistent read operations.
     *
     * The connection is not restricted to read-only operations.
     * The caller must commit or roll back and close the connection.
     *
     * @return a connection with an active deferred transaction
     * @throws SQLException if the transaction cannot be started
     */
    public Connection openReadTransaction() throws SQLException {
        return openTransaction(dataSource);
    }

    /**
     * Opens a connection with an active IMMEDIATE transaction.
     * The caller must commit or roll back and close the connection.
     *
     * @return a connection with an active write transaction
     * @throws SQLException if the transaction cannot be started
     */
    public Connection openImmediateTransaction() throws SQLException {
        return openTransaction(immediateDataSource);
    }

    /**
     * Commits an active write transaction without starting another one.
     * The caller must close the connection after a successful commit.
     *
     * @param connection the SQLite connection with an active write transaction
     * @throws SQLException if the transaction cannot be committed
     */
    public static void commitAndEndTransaction(Connection connection) throws SQLException {
        // SQLite JDBC's commit() immediately starts another transaction, which can
        // fail for IMMEDIATE mode even after the original write has committed.
        try (Statement statement = connection.createStatement()) {
            statement.execute("COMMIT");
        }
    }

    /**
     * Opens a transaction using the supplied configured data source.
     *
     * @param source the configured SQLite data source
     * @return a connection with an active transaction
     * @throws SQLException if the transaction cannot be started
     */
    private Connection openTransaction(SQLiteDataSource source)
            throws SQLException {

        Connection connection = source.getConnection();

        try {
            connection.setAutoCommit(false);
            return connection;

        } catch (SQLException | RuntimeException exception) {
            try {
                connection.close();
            } catch (SQLException closeException) {
                exception.addSuppressed(closeException);
            }

            throw exception;
        }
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
