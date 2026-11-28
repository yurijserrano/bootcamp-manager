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
     * Inserts a new enrollment without completed contents.
     *
     * @param enrollment the enrollment to persist
     * @throws NullPointerException     if enrollment is null
     * @throws IllegalArgumentException if the enrollment
     *                                  already has completed contents
     * @throws SQLException             if persistence fails
     */
    public void insert(Enrollment enrollment) throws SQLException {
        Objects.requireNonNull(enrollment, "Enrollment cannot be null");

        if (!enrollment.getCompletedContents().isEmpty()) {
            throw new IllegalArgumentException("Cannot insert an enrollment with completed contents");
        }

        String sql = """
                INSERT INTO enrollments
                    (id, developer_id, bootcamp_id)
                VALUES (?, ?, ?)
                """;

        try (Connection connection = connectionFactory.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, enrollment.getId());
            statement.setLong(2, enrollment.getDeveloper().getId());
            statement.setLong(3, enrollment.getBootcamp().getId());

            statement.executeUpdate();
        }

        enrollment.getBootcamp().lockContents();
    }

    /**
     * Finds an enrollment and restores its completed contents.
     *
     * @param id the enrollment identifier
     * @return the enrollment, or an empty Optional if not found
     * @throws SQLException if the query fails or persisted data
     *                      cannot be reconstructed
     */
    public Optional<Enrollment> findById(long id) throws SQLException {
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

        try (Connection connection = connectionFactory.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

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
                .findById(developerId)
                .orElseThrow(() -> new SQLException(
                        "Developer not found: " + developerId));

        Bootcamp bootcamp = new SqliteBootcampDao(connectionFactory)
                .findById(bootcampId)
                .orElseThrow(() -> new SQLException(
                        "Bootcamp not found: " + bootcampId));

        Enrollment enrollment = new Enrollment(id, developer, bootcamp);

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
     * Persists the completion of a content item for an enrollment.
     *
     * @param enrollmentId the enrollment identifier
     * @param contentId    the content identifier
     * @throws IllegalArgumentException if the enrollment or content
     *                                  is not found in the same bootcamp
     * @throws SQLException             if persistence fails
     */
    public void completeContent(long enrollmentId, long contentId) throws SQLException {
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

        try (Connection connection = connectionFactory.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, enrollmentId);
            statement.setLong(2, contentId);

            int insertedRows = statement.executeUpdate();

            if (insertedRows != 1) {
                throw new IllegalArgumentException(
                        "Enrollment or content not found in the same bootcamp");
            }
        }
    }
}
