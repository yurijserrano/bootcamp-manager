package br.com.yuriserrano.bootcampmanager.persistence.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.search.DeveloperNameNormalizer;

/**
 * Provides SQLite persistence operations for developers.
 */
public final class SqliteDeveloperDao {

    private final SqliteConnectionFactory connectionFactory;

    /**
     * Creates a developer DAO.
     *
     * @param connectionFactory the configured connection factory
     * @throws NullPointerException if connectionFactory is null
     */
    public SqliteDeveloperDao(SqliteConnectionFactory connectionFactory) {

        this.connectionFactory = Objects.requireNonNull(connectionFactory, "Connection factory cannot be null");
    }

    /**
     * Inserts a developer into the database.
     *
     * @param developer the developer to persist
     * @throws NullPointerException if developer is null
     * @throws SQLException         if the insertion fails
     */
    public void insert(Developer developer) throws SQLException {
        Objects.requireNonNull(developer, "Developer cannot be null");

        String sql = """
                INSERT INTO developers (id, name, email, name_search)
                VALUES (?, ?, ?, ?)
                """;

        try (Connection connection = connectionFactory.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, developer.getId());
            statement.setString(2, developer.getName());
            statement.setString(3, developer.getEmail());
            statement.setString(
                    4,
                    DeveloperNameNormalizer.normalize(developer.getName()));

            statement.executeUpdate();
        }
    }

    /**
     * Finds a developer using a new connection.
     *
     * @param id the developer identifier
     * @return the developer, or an empty Optional if not found
     * @throws SQLException if the query fails
     */
    public Optional<Developer> findById(long id)
            throws SQLException {

        try (Connection connection = connectionFactory.openConnection()) {
            return findById(connection, id);
        }
    }

    /**
     * Finds a developer using the caller's connection.
     * Does not commit, roll back, or close the connection.
     *
     * @param connection the caller-managed JDBC connection
     * @param id         the developer identifier
     * @return the developer, or an empty Optional if not found
     * @throws NullPointerException if connection is null
     * @throws SQLException         if the query fails
     */
    public Optional<Developer> findById(
            Connection connection, long id) throws SQLException {

        Objects.requireNonNull(
                connection, "Connection cannot be null");

        String sql = """
                SELECT id, name, email
                FROM developers
                WHERE id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return Optional.empty();
                }

                return Optional.of(readDeveloper(results));
            }
        }
    }

    /**
     * Finds developers whose names contain the given search fragment.
     *
     * @param name the name or partial name to search for
     * @return matching developers ordered by normalized name and ID
     * @throws IllegalArgumentException if the search fragment is null
     *                                  or blank after normalization
     * @throws SQLException             if the database query fails
     */
    public List<Developer> findByName(String name) throws SQLException {
        String normalizedName = DeveloperNameNormalizer.normalize(name);
        if (normalizedName.isBlank()) {
            throw new IllegalArgumentException("Developer search fragment cannot be blank");
        }

        String escapedName = normalizedName
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");

        String sql = """
                SELECT id, name, email
                FROM developers
                WHERE name_search LIKE ? ESCAPE '!'
                ORDER BY name_search, id
                """;

        try (Connection connection = connectionFactory.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, "%" + escapedName + "%");

            try (ResultSet results = statement.executeQuery()) {
                List<Developer> developers = new ArrayList<>();

                while (results.next()) {
                    developers.add(readDeveloper(results));
                }

                return developers;
            }
        }
    }

    private Developer readDeveloper(ResultSet results) throws SQLException {
        long id = results.getLong("id");
        String name = results.getString("name");
        String email = results.getString("email");

        try {
            return new Developer(id, name, email);
        } catch (IllegalArgumentException exception) {
            throw new SQLException("Invalid persisted developer data. Developer ID: " + id,
                    exception);
        }
    }

    /**
     * Inserts a developer with an ID generated by SQLite.
     *
     * @param name  the developer name
     * @param email the developer email
     * @return the persisted developer with its generated ID
     * @throws IllegalArgumentException if the name or email is null or blank
     * @throws SQLException if the insertion fails
     */
    public Developer insertWithGeneratedId(String name, String email)
            throws SQLException {

        String sql = """
                INSERT INTO developers (name, email, name_search)
                VALUES (?, ?, ?)
                RETURNING id
                """;

        Developer.validateDetails(name, email);
        String normalizedName = DeveloperNameNormalizer.normalize(name);
        String trimmedEmail = email.strip();

        try (Connection connection = connectionFactory.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, name);
            statement.setString(2, trimmedEmail);
            statement.setString(3, normalizedName);

            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    throw new SQLException(
                            "Developer insertion returned no generated ID");
                }

                long generatedId = results.getLong("id");

                // Stepping to SQLITE_DONE completes the autocommit write and reports failures.
                if (results.next()) {
                    throw new SQLException("Developer insertion returned more than one generated ID");
                }
                return new Developer(generatedId, name, trimmedEmail);
            }
        }
    }

}
