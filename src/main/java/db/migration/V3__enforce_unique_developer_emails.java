package db.migration;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Rejects conflicting legacy email addresses before adding the unique index. */
public final class V3__enforce_unique_developer_emails extends BaseJavaMigration {

    private static final String EMAIL_KEY = "CAST(email AS TEXT) COLLATE BOOTCAMP_EMAIL_V1";

    @Override
    public void migrate(Context context) throws SQLException {
        try (Statement statement = context.getConnection().createStatement()) {
            try (ResultSet duplicates = statement.executeQuery("""
                    SELECT min(id) AS first_id, max(id) AS last_id
                    FROM developers
                    GROUP BY %s
                    HAVING count(*) > 1
                    ORDER BY first_id
                    LIMIT 1
                    """.formatted(EMAIL_KEY))) {
                if (duplicates.next()) {
                    throw new SQLException("Conflicting developer IDs: "
                            + duplicates.getLong("first_id") + " and " + duplicates.getLong("last_id")
                            + ". Resolve duplicate email addresses before migrating to schema v3.");
                }
            }

            statement.executeUpdate("""
                    CREATE UNIQUE INDEX developers_email_unique ON developers (%s)
                    """.formatted(EMAIL_KEY));
        }
    }
}
