package db.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import br.com.yuriserrano.bootcampmanager.search.DeveloperNameNormalizer;

/**
 * Adds and populates normalized developer names for searching.
 */
public final class V2__add_developer_name_search extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    ALTER TABLE developers
                    ADD COLUMN name_search TEXT NOT NULL DEFAULT ''
                    """);
        }

        List<ExistingDeveloper> developers = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id, name FROM developers");
                ResultSet results = statement.executeQuery()) {

            while (results.next()) {
                developers.add(new ExistingDeveloper(
                        results.getLong("id"),
                        results.getString("name")));
            }
        }

        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE developers
                SET name_search = ?
                WHERE id = ?
                """)) {

            for (ExistingDeveloper developer : developers) {
                statement.setString(
                        1,
                        DeveloperNameNormalizer.normalize(
                                developer.name()));
                statement.setLong(2, developer.id());
                statement.addBatch();
            }

            statement.executeBatch();
        }
    }

    private record ExistingDeveloper(long id, String name) {
    }
}
