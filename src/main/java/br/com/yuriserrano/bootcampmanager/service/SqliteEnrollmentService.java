package br.com.yuriserrano.bootcampmanager.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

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

    private final SqliteConnectionFactory connectionFactory;
    private final Clock clock;
    private final SqliteDeveloperDao developerDao;
    private final SqliteBootcampDao bootcampDao;
    private final SqliteEnrollmentDao enrollmentDao;

    /**
     * Creates a SQLite-backed enrollment service
     * using an explicitly supplied clock.
     *
     * @param connectionFactory the configured connection factory
     * @param clock             the clock used for date validation
     * @throws NullPointerException if an argument is null
     */
    public SqliteEnrollmentService(
            SqliteConnectionFactory connectionFactory,
            Clock clock) {

        this.connectionFactory = Objects.requireNonNull(
                connectionFactory, "Connection factory cannot be null");

        this.clock = Objects.requireNonNull(
                clock, "Clock cannot be null");

        this.developerDao = new SqliteDeveloperDao(connectionFactory);
        this.bootcampDao = new SqliteBootcampDao(connectionFactory);
        this.enrollmentDao = new SqliteEnrollmentDao(connectionFactory);
    }

    /**
     * Enrolls an existing developer in an existing bootcamp
     * using an explicitly supplied identifier.
     *
     * @param id          the enrollment identifier
     * @param developerId the persisted developer identifier
     * @param bootcampId  the persisted bootcamp identifier
     * @return the persisted enrollment
     * @throws IllegalArgumentException if an identifier is invalid,
     *                                  a related entity does not exist,
     *                                  the bootcamp is empty or has ended,
     *                                  or the developer is already enrolled
     *                                  in the bootcamp
     * @throws IllegalStateException    if persistence fails
     */
    public Enrollment enroll(long id, long developerId,
            long bootcampId) {

        return enrollInternal(
                OptionalLong.of(id), developerId, bootcampId);
    }

    /**
     * Enrolls an existing developer in an existing bootcamp
     * using an automatically generated identifier.
     *
     * @param developerId the persisted developer identifier
     * @param bootcampId  the persisted bootcamp identifier
     * @return the persisted enrollment with its assigned identifier
     * @throws IllegalArgumentException if an identifier is invalid,
     *                                  a related entity does not exist,
     *                                  the bootcamp is empty or has ended,
     *                                  or the developer is already enrolled
     *                                  in the bootcamp
     * @throws IllegalStateException    if persistence fails
     */
    public Enrollment enroll(long developerId, long bootcampId) {

        return enrollInternal(
                OptionalLong.empty(), developerId, bootcampId);
    }

    /**
     * Coordinates enrollment creation within a single write transaction.
     *
     * @param enrollmentId the explicit identifier, or empty to generate one
     * @param developerId  the persisted developer identifier
     * @param bootcampId   the persisted bootcamp identifier
     * @return the persisted enrollment
     * @throws IllegalArgumentException if an identifier is invalid,
     *                                  a related entity does not exist,
     *                                  the bootcamp is empty or has ended,
     *                                  or the developer is already enrolled
     *                                  in the bootcamp
     * @throws IllegalStateException    if persistence fails
     */
    private Enrollment enrollInternal(
            OptionalLong enrollmentId,
            long developerId,
            long bootcampId) {

        if (developerId <= 0) {
            throw new IllegalArgumentException(
                    "Developer ID must be positive");
        }

        if (bootcampId <= 0) {
            throw new IllegalArgumentException(
                    "Bootcamp ID must be positive");
        }

        Enrollment enrollment;

        try (Connection connection = connectionFactory.openImmediateTransaction()) {

            try {
                Developer developer = developerDao
                        .findById(connection, developerId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Developer not found: " + developerId));

                Bootcamp bootcamp = bootcampDao
                        .findById(connection, bootcampId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Bootcamp not found: " + bootcampId));

                LocalDate today = LocalDate.now(clock);

                if (today.isAfter(bootcamp.getEndDate())) {
                    throw new IllegalArgumentException(
                            "Cannot enroll in a bootcamp that has already ended");
                }

                if (enrollmentDao.existsByDeveloperAndBootcamp(
                        connection, developerId, bootcampId)) {

                    throw new IllegalArgumentException(
                            "Developer is already enrolled in this bootcamp");
                }

                if (enrollmentId.isPresent()) {
                    enrollment = new Enrollment(
                            enrollmentId.getAsLong(),
                            developer,
                            bootcamp);

                    enrollmentDao.insert(connection, enrollment);

                } else {
                    enrollment = enrollmentDao.insertWithGeneratedId(
                            connection, developer, bootcamp);
                }

                connection.commit();

            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Failed to persist enrollment", exception);
        }

        enrollment.getBootcamp().lockContents();

        return enrollment;
    }

    /**
     * Finds a persisted enrollment by its identifier.
     *
     * @param id the enrollment identifier
     * @return the enrollment, or an empty Optional if not found
     * @throws IllegalStateException if persistence fails
     */
    public Optional<Enrollment> findById(long id) {
        try {
            return enrollmentDao.findById(id);

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Failed to retrieve enrollment", exception);
        }
    }

    /**
     * Completes a content item for a persisted enrollment
     * within a single write transaction.
     *
     * @param enrollmentId the enrollment identifier
     * @param contentId    the content identifier
     * @throws IllegalArgumentException if the enrollment or
     *                                  content is invalid
     * @throws IllegalStateException    if the content is already completed
     *                                  or persistence fails
     */
    public void completeContent(long enrollmentId, long contentId) {
        try (Connection connection = connectionFactory.openImmediateTransaction()) {

            try {
                Enrollment enrollment = enrollmentDao
                        .findById(connection, enrollmentId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Enrollment not found: " + enrollmentId));

                enrollment.completeContent(contentId);

                enrollmentDao.completeContent(
                        connection, enrollmentId, contentId);

                connection.commit();

            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Failed to persist content completion", exception);
        }
    }

}
