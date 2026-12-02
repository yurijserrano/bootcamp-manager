package br.com.yuriserrano.bootcampmanager.repository;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteBootcampDao;

/**
 * Adapts SQLite bootcamp persistence to the repository contract.
 */
public final class SqliteBootcampRepository implements BootcampRepository {

    private final SqliteBootcampDao dao;

    /**
     * Creates a repository backed by the supplied SQLite DAO.
     *
     * @param dao the bootcamp DAO
     * @throws NullPointerException if dao is null
     */
    public SqliteBootcampRepository(SqliteBootcampDao dao) {
        this.dao = Objects.requireNonNull(dao, "DAO cannot be null");
    }

    @Override
    public void insert(Bootcamp bootcamp) {
        Objects.requireNonNull(bootcamp, "Bootcamp cannot be null");

        try {
            if (dao.findById(bootcamp.getId()).isPresent()) {
                throw new IllegalArgumentException(
                        "Bootcamp ID is already registered");
            }

            dao.insert(bootcamp);

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Failed to persist bootcamp", exception);
        }

    }

    @Override
    public Optional<Bootcamp> findById(long id) {
        try {
            return dao.findById(id);

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Failed to find bootcamp", exception);
        }
    }

    @Override
    public List<Bootcamp> findAll() {
        try {
            return dao.findAllById();

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Failed to list bootcamps", exception);
        }
    }
}
