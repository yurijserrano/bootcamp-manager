package br.com.yuriserrano.bootcampmanager.service;

import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteBootcampDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteEnrollmentDao;

/**
 * Coordinates enrollment operations backed by SQLite.
 */
public final class SqliteEnrollmentService {

    private final SqliteDeveloperDao developerDao;
    private final SqliteBootcampDao bootcampDao;
    private final SqliteEnrollmentDao enrollmentDao;

    /**
     * Creates a SQLite-backed enrollment service.
     *
     * @param connectionFactory the configured connection factory
     * @throws NullPointerException if connectionFactory is null
     */
    public SqliteEnrollmentService(SqliteConnectionFactory connectionFactory) {

        Objects.requireNonNull(connectionFactory, "Connection factory cannot be null");

        this.developerDao = new SqliteDeveloperDao(connectionFactory);
        this.bootcampDao = new SqliteBootcampDao(connectionFactory);
        this.enrollmentDao = new SqliteEnrollmentDao(connectionFactory);
    }

    /**
     * Enrolls an existing developer in an existing bootcamp.
     *
     * @param id          the enrollment identifier
     * @param developerId the persisted developer identifier
     * @param bootcampId  the persisted bootcamp identifier
     * @return the persisted enrollment
     * @throws SQLException if a related entity is missing
     *                      or persistence fails
     */
    public Enrollment enroll(long id, long developerId,
            long bootcampId) throws SQLException {
        Developer developer = developerDao.findById(developerId)
                .orElseThrow(() -> new SQLException(
                        "Developer not found: " + developerId));

        Bootcamp bootcamp = bootcampDao.findById(bootcampId)
                .orElseThrow(() -> new SQLException(
                        "Bootcamp not found: " + bootcampId));

        Enrollment enrollment = new Enrollment(
                id, developer, bootcamp);

        enrollmentDao.insert(enrollment);

        return enrollment;
    }

    /**
     * Finds a persisted enrollment by its identifier.
     *
     * @param id the enrollment identifier
     * @return the enrollment, or an empty Optional if not found
     * @throws SQLException if persistence fails
     */
    public Optional<Enrollment> findById(long id) throws SQLException {
        return enrollmentDao.findById(id);
    }

    /**
     * Completes a content item for a persisted enrollment.
     *
     * @param enrollmentId the enrollment identifier
     * @param contentId    the content identifier
     * @throws IllegalArgumentException if the enrollment or
     *                                  content is invalid
     * @throws SQLException             if persistence fails
     */
    public void completeContent(long enrollmentId, long contentId) throws SQLException {
        Enrollment enrollment = enrollmentDao.findById(enrollmentId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Enrollment not found: " + enrollmentId));

        enrollment.completeContent(contentId);

        enrollmentDao.completeContent(enrollmentId, contentId);
    }

}
