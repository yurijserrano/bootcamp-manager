package br.com.yuriserrano.bootcampmanager.service;

import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;

/**
 * Provides developer lookups backed by SQLite.
 */
public final class SqliteDeveloperLookup implements DeveloperLookup {

    private final SqliteDeveloperDao developerDao;

    /**
     * Creates a SQLite-backed developer lookup.
     *
     * @param developerDao the developer DAO
     * @throws NullPointerException if developerDao is null
     */
    public SqliteDeveloperLookup(SqliteDeveloperDao developerDao) {
        this.developerDao = Objects.requireNonNull(
                developerDao, "Developer DAO cannot be null");
    }

    @Override
    public Optional<Developer> findById(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException(
                    "Developer ID must be positive");
        }

        try {
            return developerDao.findById(id);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Failed to retrieve developer", exception);
        }
    }

}
