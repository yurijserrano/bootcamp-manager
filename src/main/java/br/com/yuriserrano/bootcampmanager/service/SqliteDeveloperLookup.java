package br.com.yuriserrano.bootcampmanager.service;

import java.sql.SQLException;
import java.util.List;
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

    /**
     * Finds developers matching a full or partial name.
     *
     * @param name the name or search fragment
     * @return matching developers ordered by normalized name and ID
     * @throws IllegalArgumentException if the search fragment is null
     *                                  or blank after normalization
     * @throws IllegalStateException    if the database query fails
     */
    @Override
    public List<Developer> findByName(String name) {
        try {
            return developerDao.findByName(name);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Unable to retrieve developers by name",
                    exception);
        }
    }

}
