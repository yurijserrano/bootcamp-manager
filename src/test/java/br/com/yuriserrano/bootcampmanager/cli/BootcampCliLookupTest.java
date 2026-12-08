package br.com.yuriserrano.bootcampmanager.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.support.UnusedEnrollmentService;

import org.junit.jupiter.api.Test;

class BootcampCliLookupTest {

        private static final Clock FIXED_CLOCK = Clock.fixed(
                        Instant.parse("2026-11-16T15:00:00Z"),
                        ZoneId.of("America/Sao_Paulo"));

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
        void shouldDisplayBootcampLookupOption() {
                String result = runCli(
                                "0\n",
                                unexpectedLookupService());

                assertTrue(result.contains("6 - Find bootcamp by ID"));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldDisplayBootcampWhenFound() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);
                LocalDate endDate = startDate.plusDays(30);

                bootcampService.scheduleBootcamp(
                                7L, "Spring Boot", "Backend Training",
                                startDate, endDate);

                bootcampService.scheduleBootcamp(
                                42L, "Java Developer", "Java Training",
                                startDate, endDate);

                String result = runCli(
                                "6\n42\n0\n",
                                bootcampService);

                assertTrue(result.contains("Bootcamp ID:"));
                assertTrue(result.contains("Bootcamp found."));
                assertTrue(result.contains("ID:          42"));
                assertTrue(result.contains("Name:        Java Developer"));
                assertTrue(result.contains("Description: Java Training"));
                assertTrue(result.contains("Start date:  " + startDate));
                assertTrue(result.contains("End date:    " + endDate));

                assertFalse(result.contains("Name:        Spring Boot"));
                assertFalse(result.contains("Bootcamp not found."));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldDisplayEmptyContentCatalog() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                bootcampService.scheduleBootcamp(
                                42L, "Java Developer", "Java Training",
                                startDate, startDate.plusDays(30));

                String result = runCli(
                                "6\n42\n0\n",
                                bootcampService);

                assertTrue(result.contains("Bootcamp found."));

                assertTrue(result.replace("\r\n", "\n").contains("""
                                === Content Catalog ===
                                  Status:       Unlocked
                                  Contents:     0
                                  Courses:      0
                                  Mentorships:  0
                                  Available XP: 0

                                No contents found.
                                """));

                assertFalse(result.contains("Content #1"));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldDisplayMixedCatalogInInsertionOrder() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);
                LocalDate endDate = startDate.plusDays(30);

                bootcampService.scheduleBootcamp(
                                42L, "Java Developer", "Java Training",
                                startDate, endDate);

                bootcampService.scheduleBootcamp(
                                7L, "Spring Boot", "Backend Training",
                                startDate, endDate);

                bootcampService.addMentorship(
                                42L,
                                "Career Guidance",
                                "Career mentoring",
                                endDate);

                bootcampService.addCourse(
                                42L,
                                "Java Basics",
                                "Introduction to Java",
                                8);

                bootcampService.addMentorship(
                                42L,
                                "Code Review",
                                "Review exercises",
                                startDate);

                bootcampService.addCourse(
                                7L,
                                "Spring Basics",
                                "Introduction to Spring",
                                10);

                String result = runCli(
                                "6\n42\n0\n",
                                bootcampService);

                assertTrue(result.contains("Bootcamp found."));
                assertTrue(result.contains("Name:        Java Developer"));

                assertTrue(result.replace("\r\n", "\n").contains("""
                                === Content Catalog ===
                                  Status:       Unlocked
                                  Contents:     3
                                  Courses:      1
                                  Mentorships:  2
                                  Available XP: 140

                                Content #1 - Mentorship
                                  ID:          1
                                  Title:       Career Guidance
                                  Description: Career mentoring
                                  Date:        2026-12-31
                                  XP:          30

                                Content #2 - Course
                                  ID:          2
                                  Title:       Java Basics
                                  Description: Introduction to Java
                                  Duration:    8 hours
                                  XP:          80

                                Content #3 - Mentorship
                                  ID:          3
                                  Title:       Code Review
                                  Description: Review exercises
                                  Date:        2026-12-01
                                  XP:          30
                                """));

                assertFalse(result.contains("Spring Basics"));
                assertFalse(result.contains("Content #4"));
                assertFalse(result.contains("No contents found."));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldDisplayLockedContentCatalog() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                bootcampService.scheduleBootcamp(
                                42L, "Java Developer", "Java Training",
                                startDate, startDate.plusDays(30));

                bootcampService.addMentorship(
                                42L,
                                "Career Guidance",
                                "Career mentoring",
                                startDate);

                Bootcamp bootcamp = bootcampService.findById(42L)
                                .orElseThrow();

                bootcamp.lockContents();

                String result = runCli(
                                "6\n42\n0\n",
                                bootcampService);

                assertTrue(result.contains("Bootcamp found."));

                assertTrue(result.replace("\r\n", "\n").contains("""
                                === Content Catalog ===
                                  Status:       Locked
                                  Contents:     1
                                  Courses:      0
                                  Mentorships:  1
                                  Available XP: 30

                                Content #1 - Mentorship
                                  ID:          1
                                  Title:       Career Guidance
                                  Description: Career mentoring
                                  Date:        2026-12-01
                                  XP:          30
                                """));

                assertFalse(result.contains("Bootcamp catalog is locked."));
                assertFalse(result.contains("Unable to retrieve bootcamp."));
                assertTrue(result.contains("Goodbye!"));

                assertTrue(bootcamp.isContentsLocked());
                assertEquals(1, bootcamp.getContents().size());
                assertEquals(30L, bootcamp.getTotalAvailableXp());
        }

        @Test
        void shouldDisplayAvailableXpBeyondIntegerMaxValue() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                bootcampService.scheduleBootcamp(
                                42L, "Java Developer", "Java Training",
                                startDate, startDate.plusDays(30));

                int maximumDuration = Integer.MAX_VALUE / 10;

                bootcampService.addCourse(
                                42L,
                                "Java Fundamentals",
                                "Java fundamentals training",
                                maximumDuration);

                bootcampService.addCourse(
                                42L,
                                "Advanced Java",
                                "Advanced Java training",
                                maximumDuration);

                String result = runCli(
                                "6\n42\n0\n",
                                bootcampService);

                assertTrue(result.replace("\r\n", "\n").contains("""
                                === Content Catalog ===
                                  Status:       Unlocked
                                  Contents:     2
                                  Courses:      2
                                  Mentorships:  0
                                  Available XP: 4294967280
                                """));

                long maximumXpOccurrences = result.lines()
                                .filter(line -> line.strip().equals("XP:          2147483640"))
                                .count();

                assertEquals(2L, maximumXpOccurrences);
                assertFalse(result.contains("Available XP: -16"));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldKeepBootcampListingWithoutCatalogDetails() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                bootcampService.scheduleBootcamp(
                                42L, "Java Developer", "Java Training",
                                startDate, startDate.plusDays(30));

                bootcampService.addCourse(
                                42L,
                                "Java Basics",
                                "Introduction to Java",
                                8);

                bootcampService.addMentorship(
                                42L,
                                "Career Guidance",
                                "Career mentoring",
                                startDate);

                String result = runCli(
                                "5\n0\n",
                                bootcampService);

                assertTrue(result.contains("1 bootcamp found."));
                assertTrue(result.contains("Name:        Java Developer"));

                assertFalse(result.contains("=== Content Catalog ==="));
                assertFalse(result.contains("Java Basics"));
                assertFalse(result.contains("Career Guidance"));
                assertFalse(result.contains("Available XP:"));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldKeepBootcampSchedulingWithoutCatalogDetails() {
                String result = runCli(
                                """
                                                4
                                                Java Developer
                                                Java Training
                                                2026-12-01
                                                2026-12-31
                                                0
                                                """,
                                bootcampService);

                assertTrue(result.contains("Bootcamp scheduled successfully."));
                assertTrue(result.contains("Name:        Java Developer"));

                assertFalse(result.contains("=== Content Catalog ==="));
                assertFalse(result.contains("No contents found."));
                assertFalse(result.contains("Available XP:"));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldDisplayCommonDetailsForOtherContentTypes() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                Bootcamp bootcamp = bootcampService.scheduleBootcamp(
                                42L, "Java Developer", "Java Training",
                                startDate, startDate.plusDays(30));

                Content content = new Content(
                                10L,
                                "Java Workshop",
                                "Practical Java exercises") {

                        @Override
                        public int calculateXp() {
                                return 45;
                        }
                };

                bootcamp.addContent(content);

                String result = runCli(
                                "6\n42\n0\n",
                                bootcampService);

                assertTrue(result.replace("\r\n", "\n").contains("""
                                === Content Catalog ===
                                  Status:       Unlocked
                                  Contents:     1
                                  Courses:      0
                                  Mentorships:  0
                                  Available XP: 45

                                Content #1 - Content
                                  ID:          10
                                  Title:       Java Workshop
                                  Description: Practical Java exercises
                                  XP:          45
                                """));

                assertFalse(result.contains("Duration:"));
                assertFalse(result.contains("  Date:"));
                assertFalse(result.contains("No contents found."));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldAcceptIdWithSurroundingWhitespace() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                bootcampService.scheduleBootcamp(
                                42L, "Java Developer", "Java Training",
                                startDate, startDate.plusDays(30));

                String result = runCli(
                                "6\n  42  \n0\n",
                                bootcampService);

                assertTrue(result.contains("Bootcamp found."));
                assertTrue(result.contains("ID:          42"));
                assertFalse(result.contains("Invalid bootcamp ID."));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldReportMissingBootcamp() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                bootcampService.scheduleBootcamp(
                                42L, "Java Developer", "Java Training",
                                startDate, startDate.plusDays(30));

                String result = runCli(
                                "6\n999\n0\n",
                                bootcampService);

                assertTrue(result.contains("Bootcamp not found."));
                assertFalse(result.contains("Bootcamp found."));
                assertFalse(result.contains("Name:        Java Developer"));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldRejectInvalidIdsWithoutCallingService() {
                String result = runCli(
                                "6\nabc\n"
                                                + "6\n1.5\n"
                                                + "6\n0\n"
                                                + "6\n-1\n"
                                                + "6\n9223372036854775808\n"
                                                + "6\n\n"
                                                + "6\n   \n"
                                                + "0\n",
                                unexpectedLookupService());

                long invalidMessages = result.lines()
                                .filter(line -> line.contains("Invalid bootcamp ID."))
                                .count();

                assertEquals(7L, invalidMessages);
                assertFalse(result.contains("Bootcamp found."));
                assertFalse(result.contains("Bootcamp not found."));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldHandleLookupFailureWithoutExposingDetails() {
                BootcampService failingService = new BootcampService(
                                FIXED_CLOCK,
                                new InMemoryBootcampRepository()) {

                        @Override
                        public Optional<Bootcamp> findById(long id) {
                                throw new IllegalStateException(
                                                "Sensitive database details");
                        }
                };

                String result = runCli(
                                "6\n42\n0\n",
                                failingService);

                assertTrue(result.contains("Unable to retrieve bootcamp."));
                assertFalse(result.contains("Sensitive database details"));
                assertFalse(result.contains("Bootcamp not found."));
                assertFalse(result.contains("Bootcamp found."));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldExitWhenInputEndsDuringBootcampLookup() {
                String result = runCli(
                                "6\n",
                                unexpectedLookupService());

                assertTrue(result.contains("Bootcamp ID:"));
                assertFalse(result.contains("Goodbye!"));
                assertFalse(result.contains("Invalid bootcamp ID."));
                assertFalse(result.contains("Bootcamp not found."));
                assertFalse(result.contains("Bootcamp found."));

                long menuOccurrences = result.lines()
                                .filter(line -> line.contains("=== Bootcamp Manager ==="))
                                .count();

                assertEquals(1L, menuOccurrences);
        }

        private static BootcampService unexpectedLookupService() {
                return new BootcampService(
                                FIXED_CLOCK,
                                new InMemoryBootcampRepository()) {

                        @Override
                        public Optional<Bootcamp> findById(long id) {
                                throw new AssertionError(
                                                "Unexpected bootcamp lookup");
                        }
                };
        }

        private static String runCli(
                        String commands,
                        BootcampService service) {

                StringWriter output = new StringWriter();

                BootcampCli cli = new BootcampCli(
                                new StringReader(commands),
                                output,
                                UNUSED_LOOKUP,
                                UNUSED_REGISTRATION,
                                service,
                                new UnusedEnrollmentService());

                cli.run();

                return output.toString();
        }
}
