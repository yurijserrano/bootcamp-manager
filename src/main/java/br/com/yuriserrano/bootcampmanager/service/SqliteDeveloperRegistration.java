package br.com.yuriserrano.bootcampmanager.service;

import java.sql.SQLException;
import java.util.Objects;

import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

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
        try {
            return developerDao.insertWithGeneratedId(name, email);
        } catch (SQLException exception) {
            if (exception instanceof SQLiteException sqliteException
                    && sqliteException.getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE) {
                throw new DeveloperEmailAlreadyRegisteredException(exception);
            }
            throw new IllegalStateException(
                    "Failed to register developer",
                    exception);
        }
    }
}
