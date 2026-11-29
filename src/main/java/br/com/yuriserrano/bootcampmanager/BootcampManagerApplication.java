package br.com.yuriserrano.bootcampmanager;

import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Objects;

import br.com.yuriserrano.bootcampmanager.cli.BootcampCli;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;

/**
 * Entry point for the Bootcamp Manager application.
 */
public final class BootcampManagerApplication {

    private BootcampManagerApplication() {
    }

    /**
     * Starts the interactive command-line interface.
     *
     * @param args command-line arguments (currently unused)
     */
    public static void main(String[] args) {
        run(
                new InputStreamReader(
                        System.in, StandardCharsets.UTF_8),
                new OutputStreamWriter(
                        System.out, StandardCharsets.UTF_8));
    }

    /**
     * Creates and runs the CLI with the supplied streams.
     *
     * @param input  the input source
     * @param output the output destination
     */
    static void run(Reader input, Writer output) {
        BootcampCli cli = new BootcampCli(input, output);
        cli.run();
    }

    /**
     * Initializes a SQLite database at the supplied path.
     *
     * @param databasePath the database file location
     * @return the configured connection factory
     * @throws NullPointerException if databasePath is null
     */
    static SqliteConnectionFactory initializeDatabase(Path databasePath) {
        Objects.requireNonNull(databasePath, "Database path cannot be null");

        SqliteConnectionFactory factory = new SqliteConnectionFactory(databasePath);

        new SqliteSchemaMigrator(factory).migrate();

        return factory;
    }
}
