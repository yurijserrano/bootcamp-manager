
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
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.service.EnrollmentService;
import br.com.yuriserrano.bootcampmanager.support.UnusedEnrollmentService;

class BootcampCliEnrollmentListingTest {

        private static final Clock FIXED_CLOCK = Clock.fixed(
                        Instant.parse("2027-01-20T12:00:00Z"),
                        ZoneOffset.UTC);

        private static final DeveloperLookup UNUSED_LOOKUP = new DeveloperLookup() {

                @Override
                public Optional<Developer> findById(long id) {
                        throw new AssertionError(
                                        "Unexpected developer lookup by ID");
                }

                @Override
                public List<Developer> findByName(String name) {
                        throw new AssertionError(
                                        "Unexpected developer lookup by name");
                }
        };

        private static final DeveloperRegistration UNUSED_REGISTRATION = (name, email) -> {
                throw new AssertionError(
                                "Unexpected developer registration");
        };

        private final BootcampService bootcampService = new BootcampService(
                        FIXED_CLOCK,
                        new InMemoryBootcampRepository());

        @Test
        void shouldDisplayEnrollmentListingOption() {
                String result = runCli(
                                "0\n",
                                new UnusedEnrollmentService());

                assertTrue(result.contains("11 - List enrollments"));
                assertTrue(result.contains("Goodbye!"));
                assertFalse(result.contains("Invalid option."));
        }

        @Test
        void shouldListEnrollmentsInServiceOrder() {
                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                bootcamp.addContent(new Course(
                                10L, "Java Basics", "Introduction to Java", 8));

                bootcamp.addContent(new Course(
                                20L, "Advanced Java", "Advanced Topics", 12));

                bootcamp.addContent(new Mentorship(
                                30L,
                                "Career Guidance",
                                "Career mentoring",
                                LocalDate.of(2027, 1, 25)));

                Developer ruth = new Developer(
                                1L, "Ruth", "ruth@example.com");

                Developer beatriz = new Developer(
                                2L, "Beatriz", "beatriz@example.com");

                Developer yuri = new Developer(
                                3L, "Yuri", "yuri@example.com");

                Enrollment first = new Enrollment(
                                1L, ruth, bootcamp);

                Enrollment second = new Enrollment(
                                2L, beatriz, bootcamp);

                Enrollment third = new Enrollment(
                                3L, yuri, bootcamp);

                bootcamp.lockContents();

                first.completeContent(10L);

                third.completeContent(10L);
                third.completeContent(20L);
                third.completeContent(30L);

                AtomicInteger calls = new AtomicInteger();

                EnrollmentService service = listingService(() -> {
                        calls.incrementAndGet();

                        return List.of(first, second, third);
                });

                String result = runCli("11\n0\n", service);

                assertTrue(result.replace("\r\n", "\n").contains("""
                                Enrollments:
                                1 - Ruth | Java Developer | Completed: 1/3 | XP: 80/230
                                2 - Beatriz | Java Developer | Completed: 0/3 | XP: 0/230
                                3 - Yuri | Java Developer | Completed: 3/3 | XP: 230/230

                                Total enrollments: 3
                                """));

                assertEquals(1, calls.get());

                assertFalse(result.contains("No enrollments found."));
                assertFalse(result.contains("Unable to retrieve enrollments."));
                assertFalse(result.contains("Invalid option."));
                assertTrue(result.contains("Goodbye!"));

                assertEquals(1, first.getCompletedContents().size());
                assertEquals(0, second.getCompletedContents().size());
                assertEquals(3, third.getCompletedContents().size());

                assertEquals(80L, first.getEarnedXp());
                assertEquals(0L, second.getEarnedXp());
                assertEquals(230L, third.getEarnedXp());
        }

        @Test
        void shouldDisplayMessageWhenNoEnrollmentsExist() {
                AtomicInteger calls = new AtomicInteger();

                EnrollmentService service = listingService(() -> {
                        calls.incrementAndGet();

                        return List.of();
                });

                String result = runCli("11\n0\n", service);

                assertTrue(result.contains("No enrollments found."));

                assertEquals(1, calls.get());

                assertFalse(result.contains("Unable to retrieve enrollments."));
                assertFalse(result.contains("Invalid option."));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldHandleEnrollmentListingFailure() {
                AtomicInteger calls = new AtomicInteger();

                EnrollmentService service = listingService(() -> {
                        if (calls.incrementAndGet() == 1) {
                                throw new IllegalStateException(
                                                "Internal enrollment persistence failure");
                        }

                        return List.of();
                });

                String result = runCli("11\n11\n0\n", service);

                assertEquals(2, calls.get());

                int failureIndex = result.indexOf(
                                "Unable to retrieve enrollments.");

                int recoveryIndex = result.indexOf(
                                "No enrollments found.");

                int exitIndex = result.indexOf("Goodbye!");

                assertTrue(failureIndex >= 0);
                assertTrue(recoveryIndex > failureIndex);
                assertTrue(exitIndex > recoveryIndex);

                assertFalse(result.contains(
                                "Internal enrollment persistence failure"));

                assertFalse(result.contains("Total enrollments:"));
                assertFalse(result.contains("Invalid option."));
        }

        @Test
        void shouldListEnrollmentXpAboveIntegerMaximum() {
                Developer developer = new Developer(
                                1L, "Ruth", "ruth@example.com");

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                int maximumDuration = Integer.MAX_VALUE / 10;

                bootcamp.addContent(new Course(
                                10L,
                                "Java Foundations",
                                "Java Training",
                                maximumDuration));

                bootcamp.addContent(new Course(
                                20L,
                                "Advanced Java",
                                "Advanced Topics",
                                maximumDuration));

                bootcamp.addContent(new Mentorship(
                                30L,
                                "Career Guidance",
                                "Career mentoring",
                                LocalDate.of(2027, 1, 25)));

                long enrollmentId = (long) Integer.MAX_VALUE + 1L;

                Enrollment enrollment = new Enrollment(
                                enrollmentId, developer, bootcamp);

                bootcamp.lockContents();

                enrollment.completeContent(10L);
                enrollment.completeContent(20L);

                AtomicInteger calls = new AtomicInteger();

                EnrollmentService service = listingService(() -> {
                        calls.incrementAndGet();

                        return List.of(enrollment);
                });

                String result = runCli("11\n0\n", service);

                assertEquals(1, calls.get());

                assertTrue(result.replace("\r\n", "\n").contains("""
                                Enrollments:
                                2147483648 - Ruth | Java Developer | Completed: 2/3 | XP: 4294967280/4294967310

                                Total enrollments: 1
                                """));

                assertTrue(result.contains("Goodbye!"));

                assertFalse(result.contains("No enrollments found."));
                assertFalse(result.contains("Unable to retrieve enrollments."));
                assertFalse(result.contains("Invalid option."));

                assertEquals(2, enrollment.getCompletedContents().size());
                assertEquals(1, enrollment.getPendingContents().size());

                assertEquals(4_294_967_280L, enrollment.getEarnedXp());
                assertEquals(4_294_967_310L, bootcamp.getTotalAvailableXp());
        }

        private static EnrollmentService listingService(
                        Supplier<List<Enrollment>> listing) {

                return new EnrollmentService() {

                        @Override
                        public Enrollment enroll(
                                        long developerId, long bootcampId) {

                                throw new AssertionError(
                                                "Unexpected enrollment creation");
                        }

                        @Override
                        public Optional<Enrollment> findById(long enrollmentId) {
                                throw new AssertionError(
                                                "Unexpected enrollment lookup");
                        }

                        @Override
                        public List<Enrollment> getEnrollments() {
                                return listing.get();
                        }

                        @Override
                        public void completeContent(
                                        long enrollmentId, long contentId) {

                                throw new AssertionError(
                                                "Unexpected content completion");
                        }
                };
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
