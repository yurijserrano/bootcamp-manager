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
import java.util.function.LongFunction;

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

class BootcampCliEnrollmentLookupTest {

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
        void shouldDisplayEnrollmentLookupOption() {
                String result = runCli(
                                "0\n",
                                new UnusedEnrollmentService());

                assertTrue(result.contains(
                                "10 - Find enrollment by ID"));

                assertTrue(result.contains("Goodbye!"));
                assertFalse(result.contains("Invalid option."));
        }

        @Test
        void shouldDisplayEnrollmentWithPartialProgress() {
                Developer developer = new Developer(
                                1L, "Ruth", "ruth@example.com");

                Bootcamp bootcamp = new Bootcamp(
                                2L,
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

                long enrollmentId = (long) Integer.MAX_VALUE + 1L;

                Enrollment enrollment = new Enrollment(
                                enrollmentId, developer, bootcamp);

                bootcamp.lockContents();

                enrollment.completeContent(10L);

                AtomicInteger calls = new AtomicInteger();

                EnrollmentService service = lookupService(id -> {
                        calls.incrementAndGet();

                        assertEquals(enrollmentId, id);

                        return Optional.of(enrollment);
                });

                String result = runCli(
                                "10\n  " + enrollmentId + "  \n0\n",
                                service);

                assertEquals(1, calls.get());

                assertTrue(result.contains("Enrollment ID:"));

                assertTrue(result.replace("\r\n", "\n").contains("""
                                Enrollment found.
                                Enrollment ID: 2147483648
                                Developer: Ruth
                                Bootcamp: Java Developer
                                Completed contents: 1
                                Pending contents: 2
                                Earned XP: 80
                                Total available XP: 230

                                Completed contents:
                                  10 - Java Basics (80 XP)

                                Pending contents:
                                  20 - Advanced Java (120 XP)
                                  30 - Career Guidance (30 XP)
                                """));

                assertFalse(result.contains("Enrollment not found."));
                assertFalse(result.contains("Invalid enrollment ID."));
                assertFalse(result.contains("Unable to retrieve enrollment."));
                assertFalse(result.contains("Invalid option."));
                assertTrue(result.contains("Goodbye!"));

                assertEquals(1, enrollment.getCompletedContents().size());
                assertEquals(2, enrollment.getPendingContents().size());
                assertEquals(80L, enrollment.getEarnedXp());
        }

        @Test
        void shouldRejectNonNumericEnrollmentId() {
                assertInvalidEnrollmentId("abc");
        }

        @Test
        void shouldRejectBlankEnrollmentId() {
                assertInvalidEnrollmentId("");
                assertInvalidEnrollmentId("   ");
        }

        @Test
        void shouldRejectZeroEnrollmentId() {
                assertInvalidEnrollmentId("0");
        }

        @Test
        void shouldRejectNegativeEnrollmentId() {
                assertInvalidEnrollmentId("-1");
        }

        @Test
        void shouldRejectEnrollmentIdAboveLongMaximum() {
                assertInvalidEnrollmentId("9223372036854775808");
        }

        @Test
        void shouldTerminateWhenEnrollmentIdInputEnds() {
                EnrollmentService service = lookupService(id -> {
                        throw new AssertionError(
                                        "Unexpected enrollment lookup");
                });

                String result = runCli("10\n", service);

                assertTrue(result.contains("Enrollment ID: "));

                assertFalse(result.contains("Invalid enrollment ID."));
                assertFalse(result.contains("Enrollment not found."));
                assertFalse(result.contains("Unable to retrieve enrollment."));
                assertFalse(result.contains("Enrollment found."));
                assertFalse(result.contains("Goodbye!"));
                assertFalse(result.contains("Invalid option."));
        }

        @Test
        void shouldDisplayMessageWhenEnrollmentDoesNotExist() {
                AtomicInteger calls = new AtomicInteger();

                EnrollmentService service = lookupService(id -> {
                        calls.incrementAndGet();

                        assertEquals(Long.MAX_VALUE, id);

                        return Optional.empty();
                });

                String result = runCli(
                                "10\n" + Long.MAX_VALUE + "\n0\n",
                                service);

                assertEquals(1, calls.get());

                assertTrue(result.contains("Enrollment not found."));
                assertTrue(result.contains("Goodbye!"));

                assertFalse(result.contains("Enrollment found."));
                assertFalse(result.contains("Invalid enrollment ID."));
                assertFalse(result.contains("Unable to retrieve enrollment."));
                assertFalse(result.contains("Invalid option."));
        }

        @Test
        void shouldHandleEnrollmentRetrievalFailure() {
                AtomicInteger calls = new AtomicInteger();

                EnrollmentService service = lookupService(id -> {
                        calls.incrementAndGet();

                        assertEquals(1L, id);

                        throw new IllegalStateException(
                                        "Internal enrollment persistence failure");
                });

                String result = runCli("10\n1\n0\n", service);

                assertEquals(1, calls.get());

                assertTrue(result.contains("Unable to retrieve enrollment."));
                assertTrue(result.contains("Goodbye!"));

                assertFalse(result.contains(
                                "Internal enrollment persistence failure"));

                assertFalse(result.contains("Enrollment found."));
                assertFalse(result.contains("Enrollment not found."));
                assertFalse(result.contains("Invalid enrollment ID."));
                assertFalse(result.contains("Invalid option."));
        }

        @Test
        void shouldDisplayEnrollmentWithoutProgress() {
                Enrollment enrollment = createEnrollmentForProgress();

                EnrollmentService service = lookupService(id -> {
                        assertEquals(1L, id);

                        return Optional.of(enrollment);
                });

                String result = runCli("10\n1\n0\n", service);

                assertTrue(result.replace("\r\n", "\n").contains("""
                                Enrollment found.
                                Enrollment ID: 1
                                Developer: Ruth
                                Bootcamp: Java Developer
                                Completed contents: 0
                                Pending contents: 2
                                Earned XP: 0
                                Total available XP: 110

                                Completed contents:
                                  None.

                                Pending contents:
                                  10 - Java Basics (80 XP)
                                  20 - Career Guidance (30 XP)
                                """));

                assertTrue(result.contains("Goodbye!"));
                assertFalse(result.contains("Unable to retrieve enrollment."));
                assertFalse(result.contains("Invalid option."));

                assertEquals(0, enrollment.getCompletedContents().size());
                assertEquals(2, enrollment.getPendingContents().size());
                assertEquals(0L, enrollment.getEarnedXp());
        }

        @Test
        void shouldDisplayEnrollmentWithCompleteProgress() {
                Enrollment enrollment = createEnrollmentForProgress();

                enrollment.completeContent(10L);
                enrollment.completeContent(20L);

                EnrollmentService service = lookupService(id -> {
                        assertEquals(1L, id);

                        return Optional.of(enrollment);
                });

                String result = runCli("10\n1\n0\n", service);

                assertTrue(result.replace("\r\n", "\n").contains("""
                                Enrollment found.
                                Enrollment ID: 1
                                Developer: Ruth
                                Bootcamp: Java Developer
                                Completed contents: 2
                                Pending contents: 0
                                Earned XP: 110
                                Total available XP: 110

                                Completed contents:
                                  10 - Java Basics (80 XP)
                                  20 - Career Guidance (30 XP)

                                Pending contents:
                                  None.
                                """));

                assertTrue(result.contains("Goodbye!"));
                assertFalse(result.contains("Unable to retrieve enrollment."));
                assertFalse(result.contains("Invalid option."));

                assertEquals(2, enrollment.getCompletedContents().size());
                assertEquals(0, enrollment.getPendingContents().size());
                assertEquals(110L, enrollment.getEarnedXp());
        }

        @Test
        void shouldDisplayEnrollmentXpAboveIntegerMaximum() {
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

                Enrollment enrollment = new Enrollment(
                                1L, developer, bootcamp);

                bootcamp.lockContents();

                enrollment.completeContent(10L);
                enrollment.completeContent(20L);

                EnrollmentService service = lookupService(id -> {
                        assertEquals(1L, id);

                        return Optional.of(enrollment);
                });

                String result = runCli("10\n1\n0\n", service);

                assertTrue(result.replace("\r\n", "\n").contains("""
                                Completed contents: 2
                                Pending contents: 1
                                Earned XP: 4294967280
                                Total available XP: 4294967310

                                Completed contents:
                                  10 - Java Foundations (2147483640 XP)
                                  20 - Advanced Java (2147483640 XP)

                                Pending contents:
                                  30 - Career Guidance (30 XP)
                                """));

                assertTrue(result.contains("Goodbye!"));
                assertFalse(result.contains("Unable to retrieve enrollment."));
                assertFalse(result.contains("Invalid option."));

                assertEquals(2, enrollment.getCompletedContents().size());
                assertEquals(1, enrollment.getPendingContents().size());
                assertEquals(4_294_967_280L, enrollment.getEarnedXp());
                assertEquals(4_294_967_310L, bootcamp.getTotalAvailableXp());
        }

        private void assertInvalidEnrollmentId(String invalidId) {
                EnrollmentService service = lookupService(id -> {
                        throw new AssertionError(
                                        "Unexpected enrollment lookup");
                });

                String result = runCli(
                                "10\n" + invalidId + "\n0\n",
                                service);

                assertTrue(result.contains("Invalid enrollment ID."));
                assertTrue(result.contains("Goodbye!"));

                assertFalse(result.contains("Enrollment found."));
                assertFalse(result.contains("Enrollment not found."));
                assertFalse(result.contains("Unable to retrieve enrollment."));
                assertFalse(result.contains("Invalid option."));
        }

        private static Enrollment createEnrollmentForProgress() {
                Developer developer = new Developer(
                                1L, "Ruth", "ruth@example.com");

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                bootcamp.addContent(new Course(
                                10L, "Java Basics", "Introduction to Java", 8));

                bootcamp.addContent(new Mentorship(
                                20L,
                                "Career Guidance",
                                "Career mentoring",
                                LocalDate.of(2027, 1, 25)));

                Enrollment enrollment = new Enrollment(
                                1L, developer, bootcamp);

                bootcamp.lockContents();

                return enrollment;
        }

        private static EnrollmentService lookupService(
                        LongFunction<Optional<Enrollment>> lookup) {

                return new EnrollmentService() {

                        @Override
                        public Enrollment enroll(
                                        long developerId, long bootcampId) {

                                throw new AssertionError(
                                                "Unexpected enrollment creation");
                        }

                        @Override
                        public Optional<Enrollment> findById(long enrollmentId) {
                                return lookup.apply(enrollmentId);
                        }

                        @Override
                        public List<Enrollment> getEnrollments() {
                                throw new AssertionError(
                                                "Unexpected enrollment listing");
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