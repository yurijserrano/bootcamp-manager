package br.com.yuriserrano.bootcampmanager.persistence.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;

/**
 * Provides SQLite persistence operations for bootcamps.
 */
public final class SqliteBootcampDao {

    private final SqliteConnectionFactory connectionFactory;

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

                connection.commit();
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
            Connection connection, Bootcamp bootcamp) throws SQLException {

        String sql = """
                INSERT INTO contents
                    (bootcamp_id, id, position, kind,
                     title, description,
                     duration_hours, mentorship_date)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            int position = 0;

            for (Content content : bootcamp.getContents()) {
                statement.clearParameters();

                statement.setLong(1, bootcamp.getId());
                statement.setLong(2, content.getId());
                statement.setInt(3, position++);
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
     * @throws SQLException if the query fails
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
     * @param connection the caller-managed JDBC connection
     * @param id         the bootcamp identifier
     * @return the bootcamp, or an empty Optional if not found
     * @throws NullPointerException if connection is null
     * @throws SQLException         if the query fails or contains
     *                              an unsupported content type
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
                    c.kind AS content_kind,
                    c.title AS content_title,
                    c.description AS content_description,
                    c.duration_hours,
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

                Bootcamp bootcamp = new Bootcamp(
                        results.getLong("bootcamp_id"),
                        results.getString("bootcamp_name"),
                        results.getString("bootcamp_description"),
                        LocalDate.parse(results.getString("start_date")),
                        LocalDate.parse(results.getString("end_date")));

                boolean locked = results.getInt("contents_locked") == 1;

                do {
                    long contentId = results.getLong("content_id");

                    if (results.wasNull()) {
                        continue;
                    }

                    String title = results.getString("content_title");
                    String description = results.getString("content_description");
                    String kind = results.getString("content_kind");

                    Content content = switch (kind) {
                        case "COURSE" -> new Course(
                                contentId,
                                title,
                                description,
                                results.getInt("duration_hours"));

                        case "MENTORSHIP" -> new Mentorship(
                                contentId,
                                title,
                                description,
                                LocalDate.parse(
                                        results.getString("mentorship_date")));

                        default -> throw new SQLException(
                                "Unsupported content type in database: "
                                        + kind);
                    };

                    bootcamp.addContent(content);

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
     * @return an unmodifiable list of bootcamps ordered by ID
     * @throws SQLException if a query fails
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

                return new Bootcamp(
                        generatedId,
                        trimmedName,
                        trimmedDescription,
                        startDate,
                        endDate);
            }
        }
    }

}
