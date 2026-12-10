package br.com.yuriserrano.bootcampmanager.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.support.UnusedEnrollmentService;

class BootcampCliCourseTest {

        private static final Clock FIXED_CLOCK = Clock.fixed(
                        Instant.parse("2026-11-16T15:00:00Z"),
                        ZoneId.of("America/Sao_Paulo"));

        private static final LocalDate START_DATE = LocalDate.of(2027, 1, 10);

        private static final LocalDate END_DATE = START_DATE.plusDays(60);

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

        private final InMemoryBootcampRepository repository = new InMemoryBootcampRepository();

        private final BootcampService bootcampService = new BootcampService(FIXED_CLOCK, repository);

        @Test
        void shouldDisplayCourseAdditionOption() {
                String result = runCli(
                                "0\n",
                                unexpectedCourseAdditionService());

                assertTrue(result.contains("7 - Add course to bootcamp"));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldAddCoursesAndDisplayTheirDetails() {
                registerBootcamp();

                bootcampService.scheduleBootcamp(
                                2L,
                                "Spring Boot",
                                "Backend Training",
                                START_DATE,
                                END_DATE);

                String result = runCli(
                                """
                                                7
                                                  1
                                                  Java Basics
                                                  Introduction to Java
                                                  8
                                                7
                                                1
                                                Java OOP
                                                Object-oriented programming
                                                12
                                                0
                                                """,
                                bootcampService);

                assertEquals(
                                2L,
                                result.lines()
                                                .filter("Course added successfully."::equals)
                                                .count());

                assertTrue(result.contains("ID:          1"));
                assertTrue(result.contains("Title:       Java Basics"));
                assertTrue(result.contains(
                                "Description: Introduction to Java"));
                assertTrue(result.contains("Duration:    8 hours"));
                assertTrue(result.contains("XP:          80"));

                assertTrue(result.contains("ID:          2"));
                assertTrue(result.contains("Title:       Java OOP"));
                assertTrue(result.contains(
                                "Description: Object-oriented programming"));
                assertTrue(result.contains("Duration:    12 hours"));
                assertTrue(result.contains("XP:          120"));

                Bootcamp restored = bootcampService.findById(1L)
                                .orElseThrow();

                assertEquals(
                                List.of(1L, 2L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                Course first = assertInstanceOf(
                                Course.class, restored.getContents().get(0));

                Course second = assertInstanceOf(
                                Course.class, restored.getContents().get(1));

                assertEquals("Java Basics", first.getTitle());
                assertEquals("Introduction to Java", first.getDescription());
                assertEquals(8, first.getDurationHours());

                assertEquals("Java OOP", second.getTitle());
                assertEquals("Object-oriented programming",
                                second.getDescription());
                assertEquals(12, second.getDurationHours());

                assertTrue(
                                bootcampService.findById(2L).orElseThrow()
                                                .getContents().isEmpty());

                assertTrue(result.contains("Goodbye!"));
        }

        @ParameterizedTest
        @CsvSource({ "1, 1 hour, 10", "2, 2 hours, 20", "8, 8 hours, 80" })
        void shouldDisplayCourseDurationWhenAddedAndInCatalog(
                        int hours, String duration, int xp) {
                registerBootcamp();

                String result = runCli(
                                "7\n1\nJava Basics\nIntroduction\n" + hours + "\n6\n1\n0\n",
                                bootcampService);

                String[] sections = result.split("=== Content Catalog ===", -1);
                assertEquals(2, sections.length);
                assertTrue(sections[0].contains("Course added successfully."));
                for (String section : sections) {
                        assertTrue(section.lines().anyMatch(("  Duration:    " + duration)::equals));
                        assertTrue(section.lines().anyMatch(("  XP:          " + xp)::equals));
                }
        }

        @Test
        void shouldRejectInvalidBootcampIds() {
                for (String invalidId : List.of(
                                "abc",
                                "1.5",
                                "0",
                                "-1",
                                "9223372036854775808",
                                "",
                                "   ")) {

                        String result = runCli(
                                        "7\n" + invalidId + "\n0\n",
                                        unexpectedCourseAdditionService());

                        assertTrue(result.contains("Invalid bootcamp ID."));
                        assertFalse(result.contains("Course title:"));
                        assertFalse(result.contains("Course added successfully."));
                        assertTrue(result.contains("Goodbye!"));
                }
        }

        @Test
        void shouldRejectBlankCourseTitle() {
                for (String title : List.of("", "   ")) {
                        String result = runCli(
                                        "7\n1\n" + title + "\n0\n",
                                        unexpectedCourseAdditionService());

                        assertTrue(result.contains("Invalid course title."));
                        assertFalse(result.contains("Course description:"));
                        assertFalse(result.contains("Course added successfully."));
                        assertTrue(result.contains("Goodbye!"));
                }
        }

        @Test
        void shouldRejectBlankCourseDescription() {
                for (String description : List.of("", "   ")) {
                        String result = runCli(
                                        "7\n1\nJava Basics\n" + description + "\n0\n",
                                        unexpectedCourseAdditionService());

                        assertTrue(result.contains("Invalid course description."));
                        assertFalse(result.contains("Duration in hours:"));
                        assertFalse(result.contains("Course added successfully."));
                        assertTrue(result.contains("Goodbye!"));
                }
        }

        @Test
        void shouldRejectInvalidCourseDurations() {
                for (String duration : List.of(
                                "abc",
                                "8.5",
                                "2147483648",
                                "1_000",
                                "",
                                "   ")) {

                        String result = runCli(
                                        "7\n1\nJava Basics\nIntroduction\n"
                                                        + duration + "\n0\n",
                                        unexpectedCourseAdditionService());

                        assertTrue(result.contains("Invalid course duration."));
                        assertFalse(result.contains("Course added successfully."));
                        assertTrue(result.contains("Goodbye!"));
                }
        }

        @Test
        void shouldRejectNonPositiveCourseDurations() {
                for (String duration : List.of("0", "-1")) {
                        String result = runCli(
                                        "7\n1\nJava Basics\nIntroduction\n"
                                                        + duration + "\n0\n",
                                        unexpectedCourseAdditionService());

                        assertTrue(result.contains(
                                        "Course duration must be positive"));

                        assertFalse(result.contains("Course added successfully."));
                        assertFalse(result.contains("Invalid option."));
                        assertTrue(result.contains("Goodbye!"));
                }
        }

        @Test
        void shouldRejectCourseAdditionToMissingBootcamp() {
                registerBootcamp();

                String result = runCli(
                                "7\n999\n0\n",
                                bootcampService);

                assertTrue(result.contains("Bootcamp not found."));
                assertFalse(result.contains("Course title:"));
                assertFalse(result.contains("Course description:"));
                assertFalse(result.contains("Duration in hours:"));
                assertFalse(result.contains("Course added successfully."));
                assertFalse(result.contains("Invalid option."));

                assertTrue(
                                bootcampService.findById(1L).orElseThrow()
                                                .getContents().isEmpty());

                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldRejectDurationThatWouldCauseXpOverflow() {
                BootcampService service = unexpectedCourseAdditionService();

                for (String duration : List.of(
                                "214748365",
                                "2147483647")) {

                        String result = runCli(
                                        "7\n1\nJava Basics\nIntroduction\n"
                                                        + duration + "\n0\n",
                                        service);

                        assertTrue(result.contains(
                                        "Course duration exceeds the maximum supported hours"));

                        assertFalse(result.contains("Course added successfully."));
                        assertFalse(result.contains("Invalid option."));

                        assertTrue(
                                        service.findById(1L).orElseThrow()
                                                        .getContents().isEmpty());

                        assertTrue(result.contains("Goodbye!"));
                }
        }

        @Test
        void shouldAcceptMaximumSupportedCourseDuration() {
                registerBootcamp();

                String result = runCli(
                                "7\n1\nJava Basics\nIntroduction\n214748364\n0\n",
                                bootcampService);

                assertTrue(result.contains("Course added successfully."));
                assertTrue(result.contains("Duration:    214748364 hours"));
                assertTrue(result.contains("XP:          2147483640"));
                assertFalse(result.contains("Invalid option."));
                assertTrue(result.contains("Goodbye!"));

                Bootcamp restored = bootcampService.findById(1L)
                                .orElseThrow();

                assertEquals(1, restored.getContents().size());

                Course course = assertInstanceOf(
                                Course.class,
                                restored.getContents().get(0));

                assertEquals(1L, course.getId());
                assertEquals(214_748_364, course.getDurationHours());
                assertEquals(2_147_483_640, course.calculateXp());
        }

        @Test
        void shouldRejectCourseAdditionToLockedCatalog() {
                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                START_DATE,
                                END_DATE);

                bootcamp.addContent(new Course(
                                1L, "Java Basics", "Introduction", 8));

                bootcamp.lockContents();

                repository.insert(bootcamp);

                String result = runCli(
                                "7\n1\n0\n",
                                bootcampService);

                assertTrue(result.contains("Bootcamp catalog is locked."));

                assertFalse(result.contains("Course title:"));
                assertFalse(result.contains("Course description:"));
                assertFalse(result.contains("Duration in hours:"));
                assertFalse(result.contains("Invalid option."));

                assertFalse(result.contains("Course added successfully."));

                Bootcamp restored = bootcampService.findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());

                assertEquals(
                                List.of(1L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldHandleCourseAdditionFailureWithoutExposingDetails() {
                registerBootcamp();
                BootcampService failingService = new BootcampService(
                                FIXED_CLOCK,
                                repository) {

                        @Override
                        public Course addCourse(
                                        long bootcampId,
                                        String title,
                                        String description,
                                        int durationHours) {

                                throw new IllegalStateException(
                                                "Sensitive database failure details");
                        }
                };

                String result = runCli(
                                "7\n1\nJava Basics\nIntroduction\n8\n0\n",
                                failingService);

                assertTrue(result.contains(
                                "Unable to add course to bootcamp."));

                assertFalse(result.contains(
                                "Sensitive database failure details"));

                assertFalse(result.contains("Course added successfully."));
                assertTrue(result.contains("Goodbye!"));
                assertTrue(result.contains("Duration in hours:"));
        }

        @Test
        void shouldExitWhenInputEndsDuringCourseAddition() {
                for (String incompleteInput : List.of(
                                "7\n",
                                "7\n1\n",
                                "7\n1\nJava Basics\n",
                                "7\n1\nJava Basics\nIntroduction\n")) {

                        String result = runCli(
                                        incompleteInput,
                                        unexpectedCourseAdditionService());

                        assertEquals(
                                        1L,
                                        result.lines()
                                                        .filter("=== Bootcamp Manager ==="::equals)
                                                        .count());

                        assertFalse(result.contains("Course added successfully."));
                        assertFalse(result.contains("Invalid bootcamp ID."));
                        assertFalse(result.contains("Invalid course title."));
                        assertFalse(result.contains("Invalid course description."));
                        assertFalse(result.contains("Invalid course duration."));
                        assertFalse(result.contains("Goodbye!"));
                }
        }

        @Test
        void shouldHandleBootcampLookupFailureBeforeCourseInput() {
                BootcampService failingService = new BootcampService(
                                FIXED_CLOCK,
                                new InMemoryBootcampRepository()) {

                        @Override
                        public Optional<Bootcamp> findById(long bootcampId) {
                                throw new IllegalStateException(
                                                "Sensitive database lookup failure");
                        }

                        @Override
                        public Course addCourse(
                                        long bootcampId,
                                        String title,
                                        String description,
                                        int durationHours) {

                                throw new AssertionError(
                                                "Unexpected course addition");
                        }
                };

                String result = runCli(
                                "7\n1\n0\n",
                                failingService);

                assertTrue(result.contains(
                                "Unable to add course to bootcamp."));

                assertFalse(result.contains(
                                "Sensitive database lookup failure"));

                assertFalse(result.contains("Bootcamp not found."));
                assertFalse(result.contains("Course title:"));
                assertFalse(result.contains("Course description:"));
                assertFalse(result.contains("Duration in hours:"));
                assertFalse(result.contains("Course added successfully."));
                assertFalse(result.contains("Invalid option."));
                assertTrue(result.contains("Goodbye!"));
        }

        private void registerBootcamp() {
                bootcampService.scheduleBootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                START_DATE,
                                END_DATE);
        }

        private static BootcampService unexpectedCourseAdditionService() {
                BootcampService service = new BootcampService(
                                FIXED_CLOCK,
                                new InMemoryBootcampRepository()) {

                        @Override
                        public Course addCourse(
                                        long bootcampId,
                                        String title,
                                        String description,
                                        int durationHours) {

                                throw new AssertionError(
                                                "Unexpected course addition");
                        }
                };

                service.scheduleBootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                START_DATE,
                                END_DATE);

                return service;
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
