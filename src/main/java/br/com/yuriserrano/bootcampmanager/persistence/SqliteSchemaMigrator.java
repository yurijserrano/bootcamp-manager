package br.com.yuriserrano.bootcampmanager.persistence;

import java.util.Objects;

import org.flywaydb.core.Flyway;

/**
 * Applies versioned SQLite database migrations.
 */
public final class SqliteSchemaMigrator {

    private final SqliteConnectionFactory connectionFactory;

    /**
     * Creates a migrator using the specified connection factory.
     *
     * @param connectionFactory the configured SQLite connection factory
     * @throws NullPointerException if connectionFactory is null
     */
    public SqliteSchemaMigrator(
            SqliteConnectionFactory connectionFactory) {
        this.connectionFactory = Objects.requireNonNull(
                connectionFactory, "Connection factory cannot be null");
    }

    /**
     * Applies pending database migrations.
     *
     * @throws org.flywaydb.core.api.FlywayException
     *                                               if migration or validation
     *                                               fails
     */
    public void migrate() {
        Flyway flyway = Flyway.configure()
                .dataSource(connectionFactory.dataSource())
                .locations("classpath:db/migration")
                .load();

        flyway.migrate();
    }
}
