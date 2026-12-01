package br.com.yuriserrano.bootcampmanager.service;

import java.sql.SQLException;
import java.util.Objects;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;

/**
 * Registers developers using SQLite persistence.
 */
public final class SqliteDeveloperRegistration implements DeveloperRegistration {

    private final SqliteDeveloperDao developerDao;

    /**
     * Creates a SQLite-backed developer registration service.
     *
     * @param developerDao the developer DAO
     * @throws NullPointerException if developerDao is null
     */
    public SqliteDeveloperRegistration(SqliteDeveloperDao developerDao) {
        this.developerDao = Objects.requireNonNull(
                developerDao, "Developer DAO cannot be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Developer register(String name, String email) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Developer name cannot be blank");
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Developer email cannot be blank");
        }

        try {
            return developerDao.insertWithGeneratedId(name, email);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Failed to register developer",
                    exception);
        }
    }
}
