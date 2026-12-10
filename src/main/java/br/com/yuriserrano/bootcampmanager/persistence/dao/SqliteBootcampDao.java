package br.com.yuriserrano.bootcampmanager.persistence.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongFunction;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;

/**
 * Provides SQLite persistence operations for bootcamps.
 */
public final class SqliteBootcampDao {

    private static final String INSERT_CONTENT_SQL = """
            INSERT INTO contents
                (bootcamp_id, id, position, kind,
                 title, description,
                 duration_hours, mentorship_date)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private final SqliteConnectionFactory connectionFactory;

    /**
     * Reconstructs a persisted course without silently converting
     * incompatible duration values.
     *
     * @param results     the current database result row
     * @param bootcampId  the bootcamp identifier
     * @param contentId   the content identifier
     * @param title       the persisted course title
     * @param description the persisted course description
     * @return the reconstructed course
     * @throws SQLException if the persisted course data is invalid
     *                      or cannot be read
     */
    private Course readCourse(
            ResultSet results,
            long bootcampId,
            long contentId,
            String title,
            String description) throws SQLException {

        String context = "Bootcamp ID: " + bootcampId
                + ", content ID: " + contentId;

        String storageType = results.getString("duration_storage_type");

        if (!"integer".equals(storageType)) {
            throw new SQLException(
                    "Invalid persisted course duration type. "
                            + context);
        }

        long persistedDuration = results.getLong("duration_hours");

        try {
            int durationHours = Math.toIntExact(persistedDuration);

            return new Course(
                    contentId,
                    title,
                    description,
                    durationHours);

        } catch (ArithmeticException | IllegalArgumentException exception) {
            throw new SQLException(
                    "Invalid persisted course data. "
                            + context,
                    exception);
        }
    }

    /**
     * Reconstructs a persisted mentorship and rejects invalid
     * date values or incompatible content data.
     *
     * @param results     the current database result row
     * @param bootcampId  the bootcamp identifier
     * @param contentId   the content identifier
     * @param title       the persisted mentorship title
     * @param description the persisted mentorship description
     * @return the reconstructed mentorship
     * @throws SQLException if the persisted mentorship data is invalid
     *                      or cannot be read
     */
    private Mentorship readMentorship(
            ResultSet results,
            long bootcampId,
            long contentId,
            String title,
            String description) throws SQLException {

        String context = "Bootcamp ID: " + bootcampId
                + ", content ID: " + contentId;

        String persistedDate = results.getString("mentorship_date");

        if (persistedDate == null) {
            throw new SQLException(
                    "Invalid persisted mentorship data. "
                            + context);
        }

        try {
            LocalDate date = LocalDate.parse(persistedDate);

            return new Mentorship(
                    contentId,
                    title,
                    description,
                    date);

        } catch (DateTimeParseException | IllegalArgumentException exception) {
            throw new SQLException(
                    "Invalid persisted mentorship data. "
                            + context,
                    exception);
        }
    }

    /**
     * Creates a bootcamp DAO.
     *
     * @param connectionFactory the configured connection factory
     * @throws NullPointerException if connectionFactory is null
     */
    public SqliteBootcampDao(SqliteConnectionFactory connectionFactory) {
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "Connection factory cannot be null");
    }

    /**
     * Inserts a bootcamp and its contents in a single transaction.
     *
     * @param bootcamp the bootcamp to persist
     * @throws NullPointerException     if bootcamp is null
     * @throws IllegalArgumentException if a content type is unsupported
     * @throws SQLException             if persistence fails
     */
    public void insert(Bootcamp bootcamp) throws SQLException {
        Objects.requireNonNull(bootcamp, "Bootcamp cannot be null");

        try (Connection connection = connectionFactory.openConnection()) {
            connection.setAutoCommit(false);

            try {
                insertBootcamp(connection, bootcamp);
                insertContents(connection, bootcamp);

                if (bootcamp.isContentsLocked()) {
                    lockCatalog(connection, bootcamp.getId());
                }

                SqliteConnectionFactory.commitAndEndTransaction(connection);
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

    private void insertBootcamp(
            Connection connection, Bootcamp bootcamp) throws SQLException {

        String sql = """
                INSERT INTO bootcamps
                    (id, name, description, start_date, end_date)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, bootcamp.getId());
            statement.setString(2, bootcamp.getName());
            statement.setString(3, bootcamp.getDescription());
            statement.setString(4, bootcamp.getStartDate().toString());
            statement.setString(5, bootcamp.getEndDate().toString());

            statement.executeUpdate();
        }
    }

    private void insertContents(
            Connection connection,
            Bootcamp bootcamp) throws SQLException {

        try (PreparedStatement statement = connection.prepareStatement(INSERT_CONTENT_SQL)) {

            long position = 0;

            for (Content content : bootcamp.getContents()) {
                bindContent(
                        statement,
                        bootcamp.getId(),
                        position++,
                        content);

                statement.executeUpdate();
            }
        }
    }

    private void lockCatalog(Connection connection, long bootcampId) throws SQLException {

        String sql = """
                UPDATE bootcamps
                SET contents_locked = 1
                WHERE id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, bootcampId);
            statement.executeUpdate();
        }
    }

    /**
     * Finds a bootcamp using a new connection.
     *
     * @param id the bootcamp identifier
     * @return the bootcamp, or an empty Optional if not found
     * @throws SQLException if retrieval fails or persisted bootcamp
     *                      or content data is invalid
     */
    public Optional<Bootcamp> findById(long id)
            throws SQLException {

        try (Connection connection = connectionFactory.openConnection()) {
            return findById(connection, id);
        }
    }

    /**
     * Finds a bootcamp using the caller's connection.
     * Does not commit, roll back, or close the connection.
     *
     * <p>
     * Reconstructs the content catalog in persisted position order.
     * Validates stored content coordinates and domain invariants
     * before returning the bootcamp.
     * </p>
     *
     * @param connection the caller-managed JDBC connection
     * @param id         the bootcamp identifier
     * @return the bootcamp, or an empty Optional if not found
     * @throws NullPointerException if connection is null
     * @throws SQLException         if retrieval fails or persisted bootcamp
     *                              or content data is invalid, including
     *                              unsupported content types
     */
    public Optional<Bootcamp> findById(
            Connection connection, long id) throws SQLException {

        Objects.requireNonNull(
                connection, "Connection cannot be null");

        String sql = """
                SELECT
                    b.id AS bootcamp_id,
                    b.name AS bootcamp_name,
                    b.description AS bootcamp_description,
                    b.start_date,
                    b.end_date,
                    b.contents_locked,
                    c.id AS content_id,
                    typeof(c.id) AS content_id_storage_type,
                    c.position AS content_position,
                    typeof(c.position) AS position_storage_type,
                    c.kind AS content_kind,
                    c.title AS content_title,
                    c.description AS content_description,
                    c.duration_hours,
                    typeof(c.duration_hours) AS duration_storage_type,
                    c.mentorship_date
                FROM bootcamps b
                LEFT JOIN contents c ON c.bootcamp_id = b.id
                WHERE b.id = ?
                ORDER BY c.position
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return Optional.empty();
                }

                Bootcamp bootcamp;

                try {
                    bootcamp = new Bootcamp(
                            results.getLong("bootcamp_id"),
                            results.getString("bootcamp_name"),
                            results.getString("bootcamp_description"),
                            LocalDate.parse(results.getString("start_date")),
                            LocalDate.parse(results.getString("end_date")));

                } catch (DateTimeParseException | IllegalArgumentException exception) {
                    throw new SQLException(
                            "Invalid persisted bootcamp data. Bootcamp ID: " + id,
                            exception);
                }

                boolean locked = results.getInt("contents_locked") == 1;

                do {
                    String contentIdStorageType = results.getString(
                            "content_id_storage_type");

                    if ("null".equals(contentIdStorageType)) {
                        continue;
                    }

                    if (!"integer".equals(contentIdStorageType)) {
                        throw new SQLException(
                                "Invalid persisted content ID type. Bootcamp ID: "
                                        + id);
                    }

                    long contentId = results.getLong("content_id");

                    String positionStorageType = results.getString(
                            "position_storage_type");

                    if (!"integer".equals(positionStorageType)) {
                        throw new SQLException(
                                "Invalid persisted content position type. "
                                        + "Bootcamp ID: " + id
                                        + ", content ID: " + contentId);
                    }

                    long position = results.getLong("content_position");

                    if (position < 0) {
                        throw new SQLException(
                                "Invalid persisted content position. "
                                        + "Bootcamp ID: " + id
                                        + ", content ID: " + contentId);
                    }

                    String title = results.getString("content_title");
                    String description = results.getString("content_description");
                    String kind = results.getString("content_kind");

                    Content content = switch (kind) {
                        case "COURSE" -> readCourse(
                                results,
                                id,
                                contentId,
                                title,
                                description);

                        case "MENTORSHIP" -> readMentorship(
                                results,
                                id,
                                contentId,
                                title,
                                description);

                        default -> throw new SQLException(
                                "Unsupported content type in database: "
                                        + kind);
                    };

                    try {
                        bootcamp.addContent(content);

                    } catch (IllegalArgumentException exception) {
                        throw new SQLException(
                                "Invalid persisted content data. "
                                        + "Bootcamp ID: " + id
                                        + ", content ID: " + contentId,
                                exception);
                    }

                } while (results.next());

                if (locked) {
                    bootcamp.lockContents();
                }

                return Optional.of(bootcamp);
            }
        }
    }

    /**
     * Returns all persisted bootcamps ordered by ascending ID.
     *
     * <p>
     * Each bootcamp is reconstructed using the same connection,
     * without guaranteeing a single transactional snapshot.
     * </p>
     *
     * @return an unmodifiable list of bootcamps ordered by ID
     * @throws SQLException if retrieval fails, persisted data is invalid,
     *                      or a bootcamp disappears during listing
     */
    public List<Bootcamp> findAllById() throws SQLException {

        String sql = """
                SELECT id
                FROM bootcamps
                ORDER BY id ASC
                """;

        try (Connection connection = connectionFactory.openConnection()) {

            List<Long> ids = new ArrayList<>();

            try (PreparedStatement statement = connection.prepareStatement(sql);
                    ResultSet results = statement.executeQuery()) {

                while (results.next()) {
                    ids.add(results.getLong("id"));
                }
            }

            List<Bootcamp> bootcamps = new ArrayList<>(ids.size());

            for (long id : ids) {
                Bootcamp bootcamp = findById(connection, id)
                        .orElseThrow(() -> new SQLException(
                                "Bootcamp disappeared during listing: " + id));

                bootcamps.add(bootcamp);
            }

            return List.copyOf(bootcamps);
        }
    }

    /**
     * Inserts an empty bootcamp with an ID generated by SQLite.
     *
     * @param name        the bootcamp name
     * @param description the bootcamp description
     * @param startDate   the bootcamp start date
     * @param endDate     the bootcamp end date
     * @return the persisted bootcamp with its generated ID
     * @throws IllegalArgumentException if the bootcamp details are invalid
     * @throws SQLException             if the insertion fails
     */
    public Bootcamp insertWithGeneratedId(
            String name,
            String description,
            LocalDate startDate,
            LocalDate endDate) throws SQLException {

        String sql = """
                INSERT INTO bootcamps
                    (name, description, start_date, end_date)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """;

        Bootcamp.validateDetails(
                name,
                description,
                startDate,
                endDate);
        String trimmedName = name.strip();
        String trimmedDescription = description.strip();

        try (Connection connection = connectionFactory.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, trimmedName);
            statement.setString(2, trimmedDescription);
            statement.setString(3, startDate.toString());
            statement.setString(4, endDate.toString());

            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    throw new SQLException(
                            "Bootcamp insertion returned no generated ID");
                }

                long generatedId = results.getLong("id");

                // Stepping to SQLITE_DONE completes the autocommit write and reports failures.
                if (results.next()) {
                    throw new SQLException("Bootcamp insertion returned more than one generated ID");
                }
                return new Bootcamp(
                        generatedId,
                        trimmedName,
                        trimmedDescription,
                        startDate,
                        endDate);
            }
        }
    }

    /**
     * Binds the values of a content item to an insertion statement.
     *
     * @param statement  the prepared insertion statement
     * @param bootcampId the associated bootcamp identifier
     * @param position   the content position within the catalog
     * @param content    the content to persist
     * @throws IllegalArgumentException if the content type is unsupported
     * @throws SQLException             if binding fails
     */
    private void bindContent(
            PreparedStatement statement,
            long bootcampId,
            long position,
            Content content) throws SQLException {

        statement.clearParameters();

        statement.setLong(1, bootcampId);
        statement.setLong(2, content.getId());
        statement.setLong(3, position);
        statement.setString(5, content.getTitle());
        statement.setString(6, content.getDescription());

        if (content instanceof Course course) {
            statement.setString(4, "COURSE");
            statement.setInt(7, course.getDurationHours());
            statement.setNull(8, Types.VARCHAR);

        } else if (content instanceof Mentorship mentorship) {
            statement.setString(4, "MENTORSHIP");
            statement.setNull(7, Types.INTEGER);
            statement.setString(8, mentorship.getDate().toString());

        } else {
            throw new IllegalArgumentException(
                    "Unsupported content type: "
                            + content.getClass().getName());
        }
    }

    private record ContentCoordinates(long id, long position) {
    }

    /**
     * Determines the next content ID and position within a bootcamp.
     * Must be called within an active write transaction.
     *
     * @param connection the caller-managed JDBC connection
     * @param bootcampId the bootcamp identifier
     * @return the next content coordinates
     * @throws IllegalStateException if an ID or position cannot be generated
     * @throws SQLException          if the query fails
     */
    private ContentCoordinates nextContentCoordinates(
            Connection connection,
            long bootcampId) throws SQLException {

        String sql = """
                SELECT
                    COALESCE(MAX(id), 0) AS last_id,
                    COALESCE(MAX(position), -1) AS last_position
                FROM contents
                WHERE bootcamp_id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, bootcampId);

            try (ResultSet results = statement.executeQuery()) {

                if (!results.next()) {
                    throw new SQLException(
                            "Unable to determine content coordinates");
                }

                long lastId = results.getLong("last_id");
                long lastPosition = results.getLong("last_position");

                if (lastId == Long.MAX_VALUE) {
                    throw new IllegalStateException(
                            "Cannot generate another content ID");
                }

                if (lastPosition == Long.MAX_VALUE) {
                    throw new IllegalStateException(
                            "Cannot generate another content position");
                }

                return new ContentCoordinates(
                        lastId + 1,
                        lastPosition + 1);
            }
        }
    }

    /**
     * Adds a course to an existing bootcamp within a single write transaction.
     * The content ID and position are generated within the bootcamp.
     *
     * @param bootcampId    the bootcamp identifier
     * @param title         the course title
     * @param description   the course description
     * @param durationHours the course duration in hours
     * @return the persisted course
     * @throws IllegalArgumentException if the bootcamp does not exist
     *                                  or the supplied arguments are invalid
     * @throws IllegalStateException    if the catalog is locked or
     *                                  content coordinates are exhausted
     * @throws SQLException             if persistence fails
     */
    public Course addCourse(
            long bootcampId,
            String title,
            String description,
            int durationHours) throws SQLException {

        return addContent(
                bootcampId,
                id -> new Course(
                        id,
                        title,
                        description,
                        durationHours));
    }

    /**
     * Adds a mentorship to an existing bootcamp within a single write transaction.
     * The content ID and position are generated within the bootcamp.
     *
     * @param bootcampId  the positive bootcamp identifier
     * @param title       the mentorship title
     * @param description the mentorship description
     * @param date        the mentorship date
     * @return the persisted mentorship
     * @throws IllegalArgumentException if the bootcamp does not exist
     *                                  or the supplied arguments are invalid
     * @throws IllegalStateException    if the catalog is locked or
     *                                  content coordinates are exhausted
     * @throws SQLException             if persistence fails
     */
    public Mentorship addMentorship(
            long bootcampId,
            String title,
            String description,
            LocalDate date) throws SQLException {

        return addContent(
                bootcampId,
                id -> new Mentorship(
                        id,
                        title,
                        description,
                        date));
    }

    /**
     * Creates and appends content to an existing bootcamp
     * within a single write transaction.
     *
     * @param <T>            the content type
     * @param bootcampId     the positive bootcamp identifier
     * @param contentFactory the factory that creates content
     *                       using its generated identifier
     * @return the persisted content
     * @throws IllegalArgumentException if the bootcamp does not exist
     *                                  or the content data is invalid
     * @throws IllegalStateException    if the catalog is locked or
     *                                  content coordinates are exhausted
     * @throws SQLException             if persistence fails
     */
    private <T extends Content> T addContent(
            long bootcampId,
            LongFunction<T> contentFactory) throws SQLException {

        if (bootcampId <= 0) {
            throw new IllegalArgumentException(
                    "Bootcamp ID must be positive");
        }

        try (Connection connection = connectionFactory.openImmediateTransaction()) {

            try {
                Bootcamp bootcamp = findById(connection, bootcampId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Bootcamp not found: " + bootcampId));

                ContentCoordinates coordinates = nextContentCoordinates(connection, bootcampId);

                T content = contentFactory.apply(coordinates.id());

                bootcamp.addContent(content);

                try (PreparedStatement statement = connection.prepareStatement(INSERT_CONTENT_SQL)) {

                    bindContent(
                            statement,
                            bootcampId,
                            coordinates.position(),
                            content);

                    if (statement.executeUpdate() != 1) {
                        throw new SQLException(
                                "Content insertion did not affect exactly one row");
                    }
                }

                SqliteConnectionFactory.commitAndEndTransaction(connection);

                return content;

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
}
