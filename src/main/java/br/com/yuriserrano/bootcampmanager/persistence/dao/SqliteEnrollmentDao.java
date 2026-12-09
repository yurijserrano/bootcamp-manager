package br.com.yuriserrano.bootcampmanager.persistence.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;

/**
 * Provides SQLite persistence operations for enrollments.
 */
public final class SqliteEnrollmentDao {

    private final SqliteConnectionFactory connectionFactory;

    /**
     * Creates an enrollment DAO.
     *
     * @param connectionFactory the configured connection factory
     * @throws NullPointerException if connectionFactory is null
     */
    public SqliteEnrollmentDao(SqliteConnectionFactory connectionFactory) {
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "Connection factory cannot be null");
    }

    /**
     * Inserts an enrollment using a new connection.
     * Locks the in-memory catalog after successful persistence.
     *
     * @param enrollment the enrollment to persist
     * @throws NullPointerException     if enrollment is null
     * @throws IllegalArgumentException if the enrollment
     *                                  has completed contents
     * @throws SQLException             if persistence fails
     */
    public void insert(Enrollment enrollment) throws SQLException {
        Objects.requireNonNull(
                enrollment, "Enrollment cannot be null");

        try (Connection connection = connectionFactory.openConnection()) {
            insert(connection, enrollment);
        }

        enrollment.getBootcamp().lockContents();
    }

    /**
     * Inserts an enrollment using the caller's connection.
     * Does not commit, roll back, close the connection,
     * or lock the in-memory catalog.
     *
     * @param connection the caller-managed JDBC connection
     * @param enrollment the enrollment to persist
     * @throws NullPointerException     if an argument is null
     * @throws IllegalArgumentException if the enrollment
     *                                  has completed contents
     * @throws SQLException             if persistence fails
     */
    public void insert(
            Connection connection, Enrollment enrollment)
            throws SQLException {

        Objects.requireNonNull(
                connection, "Connection cannot be null");
        Objects.requireNonNull(
                enrollment, "Enrollment cannot be null");

        if (!enrollment.getCompletedContents().isEmpty()) {
            throw new IllegalArgumentException(
                    "Cannot insert an enrollment with completed contents");
        }

        String sql = """
                INSERT INTO enrollments
                    (id, developer_id, bootcamp_id)
                VALUES (?, ?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, enrollment.getId());
            statement.setLong(2, enrollment.getDeveloper().getId());
            statement.setLong(3, enrollment.getBootcamp().getId());

            statement.executeUpdate();
        }
    }

    /**
     * Inserts an enrollment with an automatically generated identifier
     * using the caller's connection.
     *
     * <p>
     * Does not commit, roll back, close the connection,
     * or lock the in-memory catalog.
     * The caller is responsible for managing the transaction.
     * </p>
     *
     * @param connection the caller-managed JDBC connection
     * @param developer  the developer to enroll
     * @param bootcamp   the target bootcamp
     * @return the inserted enrollment with its assigned identifier
     * @throws NullPointerException     if an argument is null
     * @throws IllegalArgumentException if the bootcamp has no contents
     * @throws SQLException             if persistence fails or a valid
     *                                  identifier cannot be retrieved
     */
    public Enrollment insertWithGeneratedId(
            Connection connection,
            Developer developer,
            Bootcamp bootcamp) throws SQLException {

        Objects.requireNonNull(
                connection, "Connection cannot be null");
        Objects.requireNonNull(
                developer, "Developer cannot be null");
        Objects.requireNonNull(
                bootcamp, "Bootcamp cannot be null");

        if (bootcamp.getContents().isEmpty()) {
            throw new IllegalArgumentException(
                    "Cannot enroll in a bootcamp without content");
        }

        String sql = """
                INSERT INTO enrollments
                    (developer_id, bootcamp_id)
                VALUES (?, ?)
                RETURNING id
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, developer.getId());
            statement.setLong(2, bootcamp.getId());

            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    throw new SQLException(
                            "Failed to retrieve generated enrollment ID");
                }

                long id = results.getLong("id");

                if (results.wasNull() || id <= 0) {
                    throw new SQLException(
                            "Invalid generated enrollment ID");
                }

                return new Enrollment(id, developer, bootcamp);
            }
        }
    }

    /**
     * Finds an enrollment within a single read transaction.
     *
     * All queries required to reconstruct the enrollment
     * observe the same transactional snapshot.
     *
     * @param id the enrollment identifier
     * @return the enrollment, or an empty Optional if not found
     * @throws SQLException if the query fails or persisted data
     *                      cannot be reconstructed
     */
    public Optional<Enrollment> findById(long id)
            throws SQLException {

        try (Connection connection = connectionFactory.openReadTransaction()) {

            try {
                Optional<Enrollment> enrollment = findById(connection, id);

                connection.commit();

                return enrollment;

            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }
        }
    }

    /**
     * Finds an enrollment using the caller's connection.
     * Restores its related entities and completed contents.
     * Does not commit, roll back, or close the connection.
     *
     * @param connection the caller-managed JDBC connection
     * @param id         the enrollment identifier
     * @return the enrollment, or an empty Optional if not found
     * @throws NullPointerException if connection is null
     * @throws SQLException         if the query fails or persisted data
     *                              cannot be reconstructed
     */
    public Optional<Enrollment> findById(
            Connection connection, long id) throws SQLException {

        Objects.requireNonNull(
                connection, "Connection cannot be null");

        String sql = """
                SELECT
                    e.developer_id,
                    e.bootcamp_id,
                    cc.content_id
                FROM enrollments e
                LEFT JOIN completed_contents cc
                    ON cc.enrollment_id = e.id
                LEFT JOIN contents c
                    ON c.bootcamp_id = cc.bootcamp_id
                    AND c.id = cc.content_id
                WHERE e.id = ?
                ORDER BY c.position
                """;

        long developerId;
        long bootcampId;
        List<Long> completedContentIds = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return Optional.empty();
                }

                developerId = results.getLong("developer_id");
                bootcampId = results.getLong("bootcamp_id");

                do {
                    long contentId = results.getLong("content_id");

                    if (!results.wasNull()) {
                        completedContentIds.add(contentId);
                    }
                } while (results.next());
            }
        }

        Developer developer = new SqliteDeveloperDao(connectionFactory)
                .findById(connection, developerId)
                .orElseThrow(() -> new SQLException(
                        "Developer not found: " + developerId));

        Bootcamp bootcamp = new SqliteBootcampDao(connectionFactory)
                .findById(connection, bootcampId)
                .orElseThrow(() -> new SQLException(
                        "Bootcamp not found: " + bootcampId));

        Enrollment enrollment;

        try {
            enrollment = new Enrollment(id, developer, bootcamp);

        } catch (IllegalArgumentException exception) {
            throw new SQLException(
                    "Cannot restore enrollment " + id,
                    exception);
        }

        for (long contentId : completedContentIds) {
            try {
                enrollment.completeContent(contentId);
            } catch (IllegalArgumentException | IllegalStateException exception) {
                throw new SQLException(
                        "Cannot restore completed content "
                                + contentId + " for enrollment " + id,
                        exception);
            }
        }

        return Optional.of(enrollment);
    }

    /**
     * Returns all persisted enrollments ordered by ascending ID.
     *
     * All enrollments are reconstructed within a single read transaction,
     * observing the same transactional snapshot.
     *
     * @return an unmodifiable list of enrollments ordered by ID
     * @throws SQLException if retrieval fails or persisted data
     *                      cannot be reconstructed
     */
    public List<Enrollment> findAllById() throws SQLException {

        String sql = """
                SELECT id
                FROM enrollments
                ORDER BY id ASC
                """;

        try (Connection connection = connectionFactory.openReadTransaction()) {

            try {
                List<Long> ids = new ArrayList<>();

                try (PreparedStatement statement = connection.prepareStatement(sql);
                        ResultSet results = statement.executeQuery()) {

                    while (results.next()) {
                        ids.add(results.getLong("id"));
                    }
                }

                List<Enrollment> enrollments = new ArrayList<>(ids.size());

                for (long id : ids) {
                    Enrollment enrollment = findById(connection, id)
                            .orElseThrow(() -> new SQLException(
                                    "Enrollment disappeared during listing: " + id));

                    enrollments.add(enrollment);
                }

                List<Enrollment> snapshot = List.copyOf(enrollments);

                connection.commit();

                return snapshot;

            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }
        }
    }

    /**
     * Persists a content completion using a new connection.
     *
     * @param enrollmentId the enrollment identifier
     * @param contentId    the content identifier
     * @throws IllegalArgumentException if the enrollment or
     *                                  content is invalid
     * @throws SQLException             if persistence fails
     */
    public void completeContent(long enrollmentId, long contentId) throws SQLException {

        try (Connection connection = connectionFactory.openConnection()) {
            completeContent(connection, enrollmentId, contentId);
        }
    }

    /**
     * Persists a content completion using the caller's connection.
     * Does not commit, roll back, or close the connection.
     *
     * @param connection   the caller-managed JDBC connection
     * @param enrollmentId the enrollment identifier
     * @param contentId    the content identifier
     * @throws NullPointerException     if connection is null
     * @throws IllegalArgumentException if the enrollment or
     *                                  content is invalid
     * @throws SQLException             if persistence fails
     */
    public void completeContent(
            Connection connection,
            long enrollmentId,
            long contentId) throws SQLException {

        Objects.requireNonNull(connection, "Connection cannot be null");

        String sql = """
                INSERT INTO completed_contents
                    (enrollment_id, bootcamp_id, content_id)
                SELECT
                    e.id, e.bootcamp_id, c.id
                FROM enrollments e
                JOIN contents c
                    ON c.bootcamp_id = e.bootcamp_id
                WHERE e.id = ?
                  AND c.id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, enrollmentId);
            statement.setLong(2, contentId);

            int insertedRows = statement.executeUpdate();

            if (insertedRows != 1) {
                throw new IllegalArgumentException(
                        "Enrollment or content not found in the same bootcamp");
            }
        }
    }

    /**
     * Checks whether a developer is already enrolled in a bootcamp
     * using a caller-managed connection.
     *
     * This operation does not commit, roll back, or close
     * the supplied connection.
     *
     * @param connection  the caller-managed connection
     * @param developerId the persisted developer identifier
     * @param bootcampId  the persisted bootcamp identifier
     * @return true if the enrollment exists, otherwise false
     * @throws NullPointerException if connection is null
     * @throws SQLException         if the query fails
     */
    public boolean existsByDeveloperAndBootcamp(
            Connection connection,
            long developerId,
            long bootcampId) throws SQLException {

        Objects.requireNonNull(
                connection, "Connection cannot be null");

        String sql = """
                SELECT 1
                FROM enrollments
                WHERE developer_id = ?
                  AND bootcamp_id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, developerId);
            statement.setLong(2, bootcampId);

            try (ResultSet results = statement.executeQuery()) {
                return results.next();
            }
        }
    }
}
