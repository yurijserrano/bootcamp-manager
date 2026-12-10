package br.com.yuriserrano.bootcampmanager.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.service.EnrollmentService;
import br.com.yuriserrano.bootcampmanager.support.UnusedEnrollmentService;

class BootcampCliEnrollmentTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2027-01-20T12:00:00Z"),
            ZoneOffset.UTC);

    private static final DeveloperLookup UNUSED_LOOKUP = new DeveloperLookup() {

        @Override
        public Optional<Developer> findById(long id) {
            throw new AssertionError("Unexpected developer lookup by ID");
        }

        @Override
        public List<Developer> findByName(String name) {
            throw new AssertionError("Unexpected developer lookup by name");
        }
    };

    private static final DeveloperRegistration UNUSED_REGISTRATION = (name, email) -> {
        throw new AssertionError("Unexpected developer registration");
    };

    private final BootcampService bootcampService = new BootcampService(
            FIXED_CLOCK,
            new InMemoryBootcampRepository());

    @Test
    void shouldDisplayEnrollmentOption() {
        String result = runCli(
                "0\n",
                new UnusedEnrollmentService());

        assertTrue(result.contains(
                "9 - Enroll developer in bootcamp"));

        assertTrue(result.contains("Goodbye!"));
        assertFalse(result.contains("Invalid option."));
    }

    @ParameterizedTest
    @ValueSource(strings = { " ", "\u2003" })
    void shouldEnrollDeveloperAndDisplayDetails(String padding) {
        Developer developer = new Developer(
                1L, "Beatriz", "beatriz@example.com");

        Bootcamp bootcamp = new Bootcamp(
                2L,
                "Java Developer",
                "Java Training",
                LocalDate.of(2027, 1, 10),
                LocalDate.of(2027, 2, 10));

        bootcamp.addContent(new Course(
                10L, "Java Basics", "Introduction to Java", 8));

        AtomicInteger calls = new AtomicInteger();

        EnrollmentService service = new EnrollmentService() {

            @Override
            public Enrollment enroll(long developerId, long bootcampId) {
                calls.incrementAndGet();

                assertEquals(1L, developerId);
                assertEquals(2L, bootcampId);

                Enrollment enrollment = new Enrollment(
                        42L, developer, bootcamp);

                bootcamp.lockContents();

                return enrollment;
            }

            @Override
            public Optional<Enrollment> findById(long enrollmentId) {
                throw new AssertionError("Unexpected enrollment lookup");
            }

            @Override
            public List<Enrollment> getEnrollments() {
                throw new AssertionError("Unexpected enrollment listing");
            }

            @Override
            public void completeContent(long enrollmentId, long contentId) {
                throw new AssertionError("Unexpected content completion");
            }
        };

        String result = runCli(
                "9\n" + padding + "1" + padding + "\n"
                        + padding + "2" + padding + "\n0\n",
                service);

        assertEquals(1, calls.get());

        assertTrue(result.contains("Developer ID:"));
        assertTrue(result.contains("Bootcamp ID:"));
        assertTrue(result.contains("Enrollment created successfully."));
        assertTrue(result.contains("Enrollment ID: 42"));
        assertTrue(result.contains("Developer: Beatriz"));
        assertTrue(result.contains("Bootcamp: Java Developer"));

        assertTrue(result.contains("Goodbye!"));
        assertFalse(result.contains("Invalid option."));
    }

    @Test
    void shouldRejectInvalidDeveloperIdsBeforeRequestingBootcamp() {
        for (String invalidId : List.of(
                "",
                "   ",
                "abc",
                "1.5",
                "0",
                "-1",
                "9223372036854775808")) {

            String result = runCli(
                    "9\n" + invalidId + "\n0\n",
                    new UnusedEnrollmentService());

            assertTrue(result.contains("Developer ID:"));
            assertTrue(result.contains("Invalid developer ID."));
            assertFalse(result.contains("Bootcamp ID:"));

            assertRejectedAndReturnedToMenu(result);
        }
    }

    @Test
    void shouldRejectInvalidBootcampIdsWithoutCallingService() {
        for (String invalidId : List.of(
                "",
                "   ",
                "abc",
                "1.5",
                "0",
                "-1",
                "9223372036854775808")) {

            String result = runCli(
                    "9\n1\n" + invalidId + "\n0\n",
                    new UnusedEnrollmentService());

            assertTrue(result.contains("Developer ID:"));
            assertTrue(result.contains("Bootcamp ID:"));
            assertTrue(result.contains("Invalid bootcamp ID."));

            assertRejectedAndReturnedToMenu(result);
        }
    }

    @Test
    void shouldExitWhenInputEndsBeforeDeveloperId() {
        String result = runCli(
                "9\n",
                new UnusedEnrollmentService());

        assertTrue(result.contains("Developer ID:"));
        assertFalse(result.contains("Bootcamp ID:"));

        assertExitedDuringEnrollment(result);
    }

    @Test
    void shouldExitWhenInputEndsBeforeBootcampId() {
        String result = runCli(
                "9\n1\n",
                new UnusedEnrollmentService());

        assertTrue(result.contains("Developer ID:"));
        assertTrue(result.contains("Bootcamp ID:"));

        assertExitedDuringEnrollment(result);
    }

    @Test
    void shouldHandleEnrollmentValidationFailure() {
        AtomicInteger calls = new AtomicInteger();

        String result = runCli(
                "9\n1\n2\n0\n",
                failingEnrollmentService(
                        new IllegalArgumentException(
                                "Internal validation details"),
                        calls));

        assertEquals(1, calls.get());

        assertTrue(result.contains("Invalid enrollment request."));
        assertFalse(result.contains("Internal validation details"));
        assertFalse(result.contains("Unable to create enrollment."));

        assertRejectedAndReturnedToMenu(result);
    }

    @Test
    void shouldHandleEnrollmentFailureWithoutExposingDetails() {
        AtomicInteger calls = new AtomicInteger();

        String result = runCli(
                "9\n1\n2\n0\n",
                failingEnrollmentService(
                        new IllegalStateException(
                                "Sensitive database failure details"),
                        calls));

        assertEquals(1, calls.get());

        assertTrue(result.contains("Unable to create enrollment."));
        assertFalse(result.contains("Sensitive database failure details"));
        assertFalse(result.contains("Invalid enrollment request."));

        assertRejectedAndReturnedToMenu(result);
    }

    private static EnrollmentService failingEnrollmentService(
            RuntimeException failure,
            AtomicInteger calls) {

        return new EnrollmentService() {

            @Override
            public Enrollment enroll(long developerId, long bootcampId) {
                calls.incrementAndGet();

                assertEquals(1L, developerId);
                assertEquals(2L, bootcampId);

                throw failure;
            }

            @Override
            public Optional<Enrollment> findById(long enrollmentId) {
                throw new AssertionError("Unexpected enrollment lookup");
            }

            @Override
            public List<Enrollment> getEnrollments() {
                throw new AssertionError("Unexpected enrollment listing");
            }

            @Override
            public void completeContent(long enrollmentId, long contentId) {
                throw new AssertionError("Unexpected content completion");
            }
        };
    }

    private static void assertRejectedAndReturnedToMenu(String result) {
        assertFalse(result.contains("Enrollment created successfully."));
        assertFalse(result.contains("Enrollment ID:"));
        assertFalse(result.contains("Invalid option."));
        assertTrue(result.contains("Goodbye!"));

        assertEquals(
                2L,
                result.lines()
                        .filter("=== Bootcamp Manager ==="::equals)
                        .count());
    }

    private static void assertExitedDuringEnrollment(String result) {
        assertFalse(result.contains("Enrollment created successfully."));
        assertFalse(result.contains("Enrollment ID:"));
        assertFalse(result.contains("Invalid developer ID."));
        assertFalse(result.contains("Invalid bootcamp ID."));
        assertFalse(result.contains("Invalid enrollment request."));
        assertFalse(result.contains("Unable to create enrollment."));
        assertFalse(result.contains("Invalid option."));
        assertFalse(result.contains("Goodbye!"));

        assertEquals(
                1L,
                result.lines()
                        .filter("=== Bootcamp Manager ==="::equals)
                        .count());
    }

    private String runCli(
            String commands,
            EnrollmentService service) {

        StringWriter output = new StringWriter();

        BootcampCli cli = new BootcampCli(
                new StringReader(commands),
                output,
                UNUSED_LOOKUP,
                UNUSED_REGISTRATION,
                bootcampService,
                service);

        cli.run();

        return output.toString();
    }
}
