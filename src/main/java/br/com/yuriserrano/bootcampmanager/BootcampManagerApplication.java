package br.com.yuriserrano.bootcampmanager;

import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Objects;
import java.time.Clock;

import br.com.yuriserrano.bootcampmanager.cli.BootcampCli;
import br.com.yuriserrano.bootcampmanager.repository.BootcampRepository;
import br.com.yuriserrano.bootcampmanager.repository.SqliteBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.service.EnrollmentService;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.SqliteDeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.SqliteDeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.service.SqliteEnrollmentService;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteBootcampDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;

/**
 * Entry point for the Bootcamp Manager application.
 */
public final class BootcampManagerApplication {

        private static final Path DEFAULT_DATABASE_PATH = Path.of("bootcamp-manager.db");

        private BootcampManagerApplication() {
        }

        /**
         * Starts the application using standard input and output.
         *
         * @param args optional SQLite database file path
         */
        public static void main(String[] args) {
                int exitCode = start(
                                args,
                                new InputStreamReader(System.in, StandardCharsets.UTF_8),
                                new OutputStreamWriter(System.out, StandardCharsets.UTF_8),
                                new OutputStreamWriter(System.err, StandardCharsets.UTF_8));

                if (exitCode != 0) {
                        System.exit(exitCode);
                }
        }

        /**
         * Initializes the database and starts the CLI.
         *
         * @param args   optional database path
         * @param input  the input source
         * @param output the output destination
         * @param errors the error destination
         * @return zero on success, nonzero on failure
         */
        static int start(
                        String[] args,
                        Reader input,
                        Writer output,
                        Writer errors) {

                Objects.requireNonNull(args, "Arguments cannot be null");

                PrintWriter errorOutput = new PrintWriter(
                                Objects.requireNonNull(errors, "Errors cannot be null"),
                                true);

                if (args.length > 1
                                || (args.length == 1 && args[0].isBlank())) {
                        errorOutput.println(
                                        "Usage: BootcampManagerApplication [database-path]");
                        return 2;
                }

                SqliteConnectionFactory factory;

                try {
                        Path databasePath = args.length == 0
                                        ? DEFAULT_DATABASE_PATH
                                        : Path.of(args[0]);

                        factory = initializeDatabase(databasePath);
                } catch (RuntimeException exception) {
                        errorOutput.println(
                                        "Failed to initialize database: "
                                                        + exception.getMessage());
                        return 1;
                }

                SqliteDeveloperDao developerDao = new SqliteDeveloperDao(factory);

                DeveloperLookup developerLookup = new SqliteDeveloperLookup(developerDao);

                DeveloperRegistration developerRegistration = new SqliteDeveloperRegistration(developerDao);

                SqliteBootcampDao bootcampDao = new SqliteBootcampDao(factory);

                BootcampRepository bootcampRepository = new SqliteBootcampRepository(bootcampDao);

                Clock clock = Clock.systemDefaultZone();

                BootcampService bootcampService = new BootcampService(
                                clock,
                                bootcampRepository);

                EnrollmentService enrollmentService = new SqliteEnrollmentService(
                                factory,
                                clock);

                run(
                                input,
                                output,
                                developerLookup,
                                developerRegistration,
                                bootcampService,
                                enrollmentService);
                return 0;

        }

        /**
         * Creates and runs the CLI with the supplied dependencies.
         *
         * @param input                 the input source
         * @param output                the output destination
         * @param developerLookup       the developer lookup service
         * @param developerRegistration the developer registration service
         * @param bootcampService       the bootcamp service
         * @param enrollmentService     the enrollment service
         */
        static void run(
                        Reader input,
                        Writer output,
                        DeveloperLookup developerLookup,
                        DeveloperRegistration developerRegistration,
                        BootcampService bootcampService,
                        EnrollmentService enrollmentService) {

                BootcampCli cli = new BootcampCli(
                                input,
                                output,
                                developerLookup,
                                developerRegistration,
                                bootcampService,
                                enrollmentService);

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
