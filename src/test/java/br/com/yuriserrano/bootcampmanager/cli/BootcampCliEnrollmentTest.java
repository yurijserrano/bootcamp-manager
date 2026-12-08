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

    private static final DeveloperRegistration UNUSED_REGISTRATION =
            (name, email) -> {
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

    @Test
    void shouldEnrollDeveloperAndDisplayDetails() {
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
            public void completeContent(long enrollmentId, long contentId) {
                throw new AssertionError("Unexpected content completion");
            }
        };

        String result = runCli(
                "9\n 1 \n 2 \n0\n",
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
