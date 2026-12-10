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

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.support.UnusedEnrollmentService;

class BootcampCliMentorshipTest {
        private static final Clock FIXED_CLOCK = Clock.fixed(
                        Instant.parse("2026-11-16T15:00:00Z"),
                        ZoneId.of("America/Sao_Paulo"));

        private static final LocalDate START_DATE = LocalDate.of(2027, 1, 10);
        private static final LocalDate END_DATE = LocalDate.of(2027, 3, 10);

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
        void shouldDisplayMentorshipAdditionOption() {
                String result = runCli(
                                "0\n",
                                unexpectedMentorshipAdditionService());

                assertTrue(result.contains(
                                "8 - Add mentorship to bootcamp"));

                assertTrue(result.contains("Goodbye!"));
                assertFalse(result.contains("Invalid option."));
        }

        @Test
        void shouldAddMentorshipsToBootcampAndDisplayDetails() {
                registerBootcamp();

                bootcampService.addCourse(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8);

                String result = runCli(
                                "8\n 1 \n Career Guidance \n Career mentoring \n 2027-01-10 \n"
                                                + "8\n1\nCode Review\nReview exercises\n2027-03-10\n"
                                                + "0\n",
                                bootcampService);

                assertEquals(
                                2L,
                                result.lines()
                                                .filter("Mentorship added successfully."::equals)
                                                .count());

                assertTrue(result.contains("ID:          2"));
                assertTrue(result.contains("Title:       Career Guidance"));
                assertTrue(result.contains("Description: Career mentoring"));
                assertTrue(result.contains("Date:        2027-01-10"));

                assertTrue(result.contains("ID:          3"));
                assertTrue(result.contains("Title:       Code Review"));
                assertTrue(result.contains("Description: Review exercises"));
                assertTrue(result.contains("Date:        2027-03-10"));

                assertEquals(
                                2L,
                                result.lines()
                                                .filter(line -> line.strip().equals("XP:          30"))
                                                .count());

                Bootcamp restored = bootcampService.findById(1L)
                                .orElseThrow();

                assertEquals(
                                List.of(1L, 2L, 3L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                Course existing = assertInstanceOf(
                                Course.class,
                                restored.getContents().get(0));

                Mentorship first = assertInstanceOf(
                                Mentorship.class,
                                restored.getContents().get(1));

                Mentorship second = assertInstanceOf(
                                Mentorship.class,
                                restored.getContents().get(2));

                assertEquals(80, existing.calculateXp());

                assertEquals("Career Guidance", first.getTitle());
                assertEquals("Career mentoring", first.getDescription());
                assertEquals(START_DATE, first.getDate());
                assertEquals(30, first.calculateXp());

                assertEquals("Code Review", second.getTitle());
                assertEquals("Review exercises", second.getDescription());
                assertEquals(END_DATE, second.getDate());
                assertEquals(30, second.calculateXp());

                assertFalse(result.contains("Invalid option."));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldRejectInvalidBootcampIdsWithoutCallingService() {
                BootcampService service = new BootcampService(
                                FIXED_CLOCK, repository) {

                        @Override
                        public Optional<Bootcamp> findById(long bootcampId) {
                                throw new AssertionError(
                                                "Unexpected bootcamp lookup");
                        }

                        @Override
                        public Mentorship addMentorship(
                                        long bootcampId,
                                        String title,
                                        String description,
                                        LocalDate date) {

                                throw new AssertionError(
                                                "Unexpected mentorship addition");
                        }
                };

                String result = runCli(
                                "8\nabc\n"
                                                + "8\n0\n"
                                                + "8\n-1\n"
                                                + "8\n9223372036854775808\n"
                                                + "8\n \n"
                                                + "0\n",
                                service);

                assertEquals(
                                5L,
                                result.lines()
                                                .filter(line -> line.endsWith("Invalid bootcamp ID."))
                                                .count());

                assertNoMentorshipPrompts(result);
                assertRejectedAndReturnedToMenu(result);

                assertTrue(repository.findAll().isEmpty());
        }

        @Test
        void shouldRejectMissingBootcampBeforeMentorshipInput() {
                String result = runCli(
                                "8\n999\n0\n",
                                unexpectedMentorshipAdditionService());

                assertTrue(result.contains("Bootcamp not found."));
                assertNoMentorshipPrompts(result);
                assertRejectedAndReturnedToMenu(result);

                assertTrue(repository.findAll().isEmpty());
        }

        @Test
        void shouldRejectMentorshipAdditionToLockedCatalog() {
                Bootcamp bootcamp = registerBootcamp();

                bootcamp.addContent(new Course(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                bootcamp.lockContents();

                String result = runCli(
                                "8\n1\n0\n",
                                unexpectedMentorshipAdditionService());

                assertTrue(result.contains("Bootcamp catalog is locked."));
                assertNoMentorshipPrompts(result);
                assertRejectedAndReturnedToMenu(result);

                Bootcamp restored = bootcampService.findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());

                assertEquals(
                                List.of(1L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());
        }

        @Test
        void shouldRejectBlankMentorshipTitleBeforeRequestingDescription() {
                registerBootcamp();

                String result = runCli(
                                "8\n1\n   \n0\n",
                                unexpectedMentorshipAdditionService());

                assertTrue(result.contains("Mentorship title:"));
                assertTrue(result.contains("Invalid mentorship title."));
                assertFalse(result.contains("Mentorship description:"));
                assertFalse(result.contains("Mentorship date (yyyy-MM-dd):"));

                assertRejectedAndReturnedToMenu(result);
                assertEmptyCatalog();
        }

        @Test
        void shouldRejectBlankMentorshipDescriptionBeforeRequestingDate() {
                registerBootcamp();

                String result = runCli(
                                "8\n1\nCareer Guidance\n   \n0\n",
                                unexpectedMentorshipAdditionService());

                assertTrue(result.contains("Mentorship description:"));
                assertTrue(result.contains("Invalid mentorship description."));
                assertFalse(result.contains("Mentorship date (yyyy-MM-dd):"));

                assertRejectedAndReturnedToMenu(result);
                assertEmptyCatalog();
        }

        @Test
        void shouldRejectInvalidMentorshipDatesBeforeCallingAddition() {
                registerBootcamp();

                for (String invalidDate : List.of(
                                "",
                                "   ",
                                "invalid",
                                "20/01/2027",
                                "2027-02-30",
                                "+10000-01-01",
                                "2027-01-32")) {

                        String result = runCli(
                                        "8\n1\nCareer Guidance\nCareer mentoring\n"
                                                        + invalidDate + "\n0\n",
                                        unexpectedMentorshipAdditionService());

                        assertTrue(result.contains("Mentorship date (yyyy-MM-dd):"));
                        assertTrue(result.contains("Invalid mentorship date."));

                        assertRejectedAndReturnedToMenu(result);
                        assertEmptyCatalog();
                }
        }

        @Test
        void shouldRejectMentorshipDatesOutsideBootcampPeriodBeforeCallingAddition() {
                registerBootcamp();

                for (LocalDate invalidDate : List.of(
                                START_DATE.minusDays(1),
                                END_DATE.plusDays(1))) {

                        String result = runCli(
                                        "8\n1\nCareer Guidance\nCareer mentoring\n"
                                                        + invalidDate + "\n0\n",
                                        unexpectedMentorshipAdditionService());

                        assertTrue(result.contains(
                                        "Mentorship date must be within the bootcamp period"));

                        assertFalse(result.contains("Invalid mentorship date."));

                        assertRejectedAndReturnedToMenu(result);
                        assertEmptyCatalog();
                }

                String result = runCli(
                                "8\n1\nCareer Guidance\nCareer mentoring\n2027-01-20\n0\n",
                                bootcampService);

                assertTrue(result.contains("Mentorship added successfully."));

                Bootcamp restored = bootcampService.findById(1L)
                                .orElseThrow();

                assertEquals(1, restored.getContents().size());
                assertEquals(1L, restored.getContents().get(0).getId());
        }

        @Test
        void shouldHandleBootcampLookupFailureBeforeMentorshipInput() {
                BootcampService service = new BootcampService(
                                FIXED_CLOCK, repository) {

                        @Override
                        public Optional<Bootcamp> findById(long bootcampId) {
                                throw new IllegalStateException(
                                                "Sensitive database failure details");
                        }

                        @Override
                        public Mentorship addMentorship(
                                        long bootcampId,
                                        String title,
                                        String description,
                                        LocalDate date) {

                                throw new AssertionError(
                                                "Unexpected mentorship addition");
                        }
                };

                String result = runCli(
                                "8\n1\n0\n",
                                service);

                assertTrue(result.contains(
                                "Unable to add mentorship to bootcamp."));

                assertFalse(result.contains(
                                "Sensitive database failure details"));

                assertNoMentorshipPrompts(result);
                assertRejectedAndReturnedToMenu(result);
        }

        @Test
        void shouldHandleMentorshipAdditionValidationFailure() {
                registerBootcamp();

                BootcampService service = new BootcampService(
                                FIXED_CLOCK, repository) {

                        @Override
                        public Mentorship addMentorship(
                                        long bootcampId,
                                        String title,
                                        String description,
                                        LocalDate date) {

                                throw new IllegalArgumentException(
                                                "Internal validation details");
                        }
                };

                String result = runCli(
                                "8\n1\nCareer Guidance\nCareer mentoring\n2027-01-20\n0\n",
                                service);

                assertTrue(result.contains(
                                "Invalid bootcamp ID or mentorship data."));

                assertFalse(result.contains("Internal validation details"));

                assertTrue(result.contains("Mentorship date (yyyy-MM-dd):"));

                assertRejectedAndReturnedToMenu(result);
                assertEmptyCatalog();
        }

        @Test
        void shouldHandleMentorshipAdditionFailureWithoutExposingDetails() {
                registerBootcamp();

                BootcampService service = new BootcampService(
                                FIXED_CLOCK, repository) {

                        @Override
                        public Mentorship addMentorship(
                                        long bootcampId,
                                        String title,
                                        String description,
                                        LocalDate date) {

                                throw new IllegalStateException(
                                                "Sensitive database failure details");
                        }
                };

                String result = runCli(
                                "8\n1\nCareer Guidance\nCareer mentoring\n2027-01-20\n0\n",
                                service);

                assertTrue(result.contains(
                                "Unable to add mentorship to bootcamp."));

                assertFalse(result.contains(
                                "Sensitive database failure details"));

                assertTrue(result.contains("Mentorship date (yyyy-MM-dd):"));

                assertRejectedAndReturnedToMenu(result);
                assertEmptyCatalog();
        }

        @Test
        void shouldExitWhenInputEndsDuringMentorshipAddition() {
                registerBootcamp();

                for (String incompleteInput : List.of(
                                "8\n",
                                "8\n1\n",
                                "8\n1\nCareer Guidance\n",
                                "8\n1\nCareer Guidance\nCareer mentoring\n")) {

                        String result = runCli(
                                        incompleteInput,
                                        unexpectedMentorshipAdditionService());

                        assertEquals(
                                        1L,
                                        result.lines()
                                                        .filter("=== Bootcamp Manager ==="::equals)
                                                        .count());

                        assertFalse(result.contains("Mentorship added successfully."));
                        assertFalse(result.contains("Invalid bootcamp ID."));
                        assertFalse(result.contains("Invalid mentorship title."));
                        assertFalse(result.contains("Invalid mentorship description."));
                        assertFalse(result.contains("Invalid mentorship date."));
                        assertFalse(result.contains("Invalid option."));
                        assertFalse(result.contains("Goodbye!"));

                        assertEmptyCatalog();
                }
        }

        private Bootcamp registerBootcamp() {
                return bootcampService.scheduleBootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                START_DATE,
                                END_DATE);
        }

        private BootcampService unexpectedMentorshipAdditionService() {
                return new BootcampService(FIXED_CLOCK, repository) {

                        @Override
                        public Mentorship addMentorship(
                                        long bootcampId,
                                        String title,
                                        String description,
                                        LocalDate date) {

                                throw new AssertionError(
                                                "Unexpected mentorship addition");
                        }
                };
        }

        private void assertEmptyCatalog() {
                assertTrue(
                                bootcampService.findById(1L)
                                                .orElseThrow()
                                                .getContents().isEmpty());
        }

        private static void assertNoMentorshipPrompts(String result) {
                assertFalse(result.contains("Mentorship title:"));
                assertFalse(result.contains("Mentorship description:"));
                assertFalse(result.contains("Mentorship date (yyyy-MM-dd):"));
        }

        private static void assertRejectedAndReturnedToMenu(String result) {
                assertFalse(result.contains("Mentorship added successfully."));
                assertFalse(result.contains("Invalid option."));
                assertTrue(result.contains("Goodbye!"));
        }

        private static String runCli(
                        String input,
                        BootcampService service) {

                StringWriter output = new StringWriter();

                BootcampCli cli = new BootcampCli(
                                new StringReader(input),
                                output,
                                UNUSED_LOOKUP,
                                UNUSED_REGISTRATION,
                                service,
                                new UnusedEnrollmentService());

                cli.run();

                return output.toString();
        }
}
