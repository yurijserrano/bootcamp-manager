package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import java.util.List;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.repository.BootcampRepository;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;

import org.junit.jupiter.api.Test;

class BootcampServiceTest {

        private static final Clock FIXED_CLOCK = Clock.fixed(
                        Instant.parse("2026-11-16T15:00:00Z"),
                        ZoneId.of("America/Sao_Paulo"));

        private final BootcampService service = new BootcampService(
                        FIXED_CLOCK,
                        new InMemoryBootcampRepository());

        @Test
        void shouldAllowBootcampStartingToday() {
                LocalDate today = LocalDate.of(2026, 11, 16);

                Bootcamp bootcamp = service.scheduleBootcamp(
                                1L, "Java Developer", "Java Training",
                                today, today.plusDays(30));

                assertEquals(today, bootcamp.getStartDate());

                assertBootcampDetails(
                                bootcamp,
                                service.findById(1L).orElseThrow());
        }

        @Test
        void shouldAllowBootcampStartingInFuture() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                Bootcamp bootcamp = service.scheduleBootcamp(
                                1L, "Java Developer", "Java Training",
                                startDate, startDate.plusDays(30));

                assertEquals(startDate, bootcamp.getStartDate());
        }

        @Test
        void shouldRejectBootcampStartingInPast() {
                LocalDate startDate = LocalDate.of(2026, 11, 14);

                assertThrows(IllegalArgumentException.class,
                                () -> service.scheduleBootcamp(
                                                1L, "Java Developer", "Java Training",
                                                startDate, startDate.plusDays(30)));

                assertTrue(service.getBootcamps().isEmpty());
        }

        @Test
        void shouldRejectNullClock() {
                assertThrows(NullPointerException.class,
                                () -> new BootcampService(
                                                null,
                                                new InMemoryBootcampRepository()));
        }

        @Test
        void shouldRejectDuplicateBootcampId() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                Bootcamp registered = service.scheduleBootcamp(
                                1L, "Java Developer", "Java Training",
                                startDate, startDate.plusDays(30));

                assertThrows(IllegalArgumentException.class,
                                () -> service.scheduleBootcamp(
                                                1L, "Advanced Java", "Advanced Training",
                                                startDate, startDate.plusDays(60)));

                assertBootcampDetails(
                                registered,
                                service.findById(1L).orElseThrow());

                assertEquals(1, service.getBootcamps().size());
        }

        @Test
        void shouldReturnEmptyWhenBootcampIdIsNotFound() {
                assertTrue(service.findById(999L).isEmpty());
        }

        @Test
        void shouldReturnUnmodifiableBootcampSnapshotInAscendingIdOrder() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                service.scheduleBootcamp(
                                20L, "Java", "Java Training",
                                startDate, startDate.plusDays(30));

                service.scheduleBootcamp(
                                3L, "Python", "Python Training",
                                startDate, startDate.plusDays(30));

                List<Bootcamp> snapshot = service.getBootcamps();

                Bootcamp third = service.scheduleBootcamp(
                                10L, "Kotlin", "Kotlin Training",
                                startDate, startDate.plusDays(30));

                assertEquals(
                                List.of(3L, 20L),
                                snapshot.stream()
                                                .map(Bootcamp::getId)
                                                .toList());

                assertThrows(
                                UnsupportedOperationException.class,
                                () -> snapshot.add(third));

                assertEquals(
                                List.of(3L, 10L, 20L),
                                service.getBootcamps().stream()
                                                .map(Bootcamp::getId)
                                                .toList());
        }

        @Test
        void shouldRejectNullRepository() {
                assertThrows(NullPointerException.class,
                                () -> new BootcampService(FIXED_CLOCK, null));
        }

        @Test
        void shouldUseInjectedRepository() {
                BootcampRepository repository = new InMemoryBootcampRepository();

                BootcampService injectedService = new BootcampService(FIXED_CLOCK, repository);

                LocalDate startDate = LocalDate.of(2026, 12, 1);

                Bootcamp bootcamp = injectedService.scheduleBootcamp(
                                42L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusDays(30));

                assertBootcampDetails(
                                bootcamp,
                                repository.findById(42L).orElseThrow());

                List<Bootcamp> bootcamps = injectedService.getBootcamps();

                assertEquals(1, bootcamps.size());

                assertBootcampDetails(bootcamp, bootcamps.get(0));
        }

        @Test
        void shouldAssignGeneratedIdWhenSchedulingBootcamp() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                service.scheduleBootcamp(
                                20L,
                                "Existing",
                                "Existing Training",
                                startDate,
                                startDate.plusDays(30));

                Bootcamp created = service.scheduleBootcamp(
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusDays(30));

                assertEquals(21L, created.getId());

                assertBootcampDetails(
                                created,
                                service.findById(21L).orElseThrow());
        }

        @Test
        void shouldRejectPastDateBeforeGeneratingId() {
                LocalDate pastDate = LocalDate.of(2026, 11, 15);
                LocalDate validDate = LocalDate.of(2026, 12, 1);

                assertThrows(IllegalArgumentException.class,
                                () -> service.scheduleBootcamp(
                                                "Java Developer",
                                                "Java Training",
                                                pastDate,
                                                pastDate.plusDays(30)));

                Bootcamp created = service.scheduleBootcamp(
                                "Java Developer",
                                "Java Training",
                                validDate,
                                validDate.plusDays(30));

                assertEquals(1L, created.getId());
        }

        @Test
        void shouldAddCoursesToRegisteredBootcamp() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                service.scheduleBootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusDays(30));

                Course first = service.addCourse(
                                1L,
                                " Java Basics ",
                                " Introduction to Java ",
                                8);

                Course second = service.addCourse(
                                1L,
                                "Java OOP",
                                "Object-oriented programming",
                                12);

                assertEquals(1L, first.getId());
                assertEquals("Java Basics", first.getTitle());
                assertEquals("Introduction to Java", first.getDescription());
                assertEquals(8, first.getDurationHours());
                assertEquals(80, first.calculateXp());

                assertEquals(2L, second.getId());
                assertEquals(120, second.calculateXp());

                Bootcamp restored = service.findById(1L)
                                .orElseThrow();

                assertEquals(
                                List.of(1L, 2L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(
                                List.of("Java Basics", "Java OOP"),
                                restored.getContents().stream()
                                                .map(Content::getTitle)
                                                .toList());
        }

        @Test
        void shouldRejectInvalidCourseAdditionWithoutChangingCatalog() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                service.scheduleBootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusDays(30));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> service.addCourse(
                                                999L, "Java Basics", "Introduction", 8));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> service.addCourse(
                                                1L, "Java Basics", "Introduction", 0));

                assertTrue(
                                service.findById(1L).orElseThrow()
                                                .getContents().isEmpty());

                Course valid = service.addCourse(
                                1L, "Java Basics", "Introduction", 8);

                assertEquals(1L, valid.getId());
        }

        @Test
        void shouldRejectCourseAdditionToLockedCatalog() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                BootcampRepository repository = new InMemoryBootcampRepository();

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusDays(30));

                bootcamp.addContent(new Course(
                                1L, "Java Basics", "Introduction", 8));

                bootcamp.lockContents();

                repository.insert(bootcamp);

                BootcampService injectedService = new BootcampService(FIXED_CLOCK, repository);

                assertThrows(
                                IllegalStateException.class,
                                () -> injectedService.addCourse(
                                                1L, "Java OOP", "OOP Training", 12));

                Bootcamp restored = injectedService
                                .findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());

                assertEquals(
                                List.of(1L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());
        }

        @Test
        void shouldAddMentorshipsToRegisteredBootcamp() {

                LocalDate startDate = LocalDate.of(2026, 12, 1);

                service.scheduleBootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusDays(30));

                LocalDate firstDate = startDate.plusDays(10);
                LocalDate secondDate = startDate.plusDays(20);

                Mentorship first = service.addMentorship(
                                1L,
                                " Career Guidance ",
                                " Career mentoring ",
                                firstDate);

                Course course = service.addCourse(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8);

                Mentorship second = service.addMentorship(
                                1L,
                                "Code Review",
                                "Review exercises",
                                secondDate);

                assertEquals(1L, first.getId());
                assertEquals("Career Guidance", first.getTitle());
                assertEquals("Career mentoring", first.getDescription());
                assertEquals(firstDate, first.getDate());
                assertEquals(30, first.calculateXp());

                assertEquals(2L, course.getId());
                assertEquals(80, course.calculateXp());

                assertEquals(3L, second.getId());
                assertEquals(secondDate, second.getDate());
                assertEquals(30, second.calculateXp());

                Bootcamp restored = service.findById(1L)
                                .orElseThrow();

                assertEquals(
                                List.of(1L, 2L, 3L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(
                                List.of(
                                                "Career Guidance",
                                                "Java Basics",
                                                "Code Review"),
                                restored.getContents().stream()
                                                .map(Content::getTitle)
                                                .toList());

                assertInstanceOf(
                                Mentorship.class,
                                restored.getContents().get(0));

                assertInstanceOf(
                                Course.class,
                                restored.getContents().get(1));

                assertInstanceOf(
                                Mentorship.class,
                                restored.getContents().get(2));
        }

        @Test
        void shouldRejectInvalidMentorshipAdditionWithoutChangingCatalog() {

                LocalDate startDate = LocalDate.of(2026, 12, 1);
                LocalDate date = startDate.plusDays(10);

                service.scheduleBootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusDays(30));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> service.addMentorship(
                                                999L,
                                                "Career Guidance",
                                                "Career mentoring",
                                                date));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> service.addMentorship(
                                                1L,
                                                "Career Guidance",
                                                "Career mentoring",
                                                null));

                assertTrue(
                                service.findById(1L).orElseThrow()
                                                .getContents().isEmpty());

                Mentorship valid = service.addMentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                date);

                assertEquals(1L, valid.getId());
                assertEquals(date, valid.getDate());
        }

        @Test
        void shouldRejectMentorshipAdditionToLockedCatalog() {

                LocalDate startDate = LocalDate.of(2026, 12, 1);

                BootcampRepository repository = new InMemoryBootcampRepository();

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusDays(30));

                bootcamp.addContent(new Course(
                                1L, "Java Basics", "Introduction", 8));

                bootcamp.lockContents();

                repository.insert(bootcamp);

                BootcampService injectedService = new BootcampService(FIXED_CLOCK, repository);

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> injectedService.addMentorship(
                                                1L,
                                                "Career Guidance",
                                                "Career mentoring",
                                                startDate.plusDays(10)));

                assertEquals(
                                "Cannot add content after enrollment has started",
                                exception.getMessage());

                Bootcamp restored = injectedService.findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());

                assertEquals(
                                List.of(1L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());
        }

        private static void assertBootcampDetails(
                        Bootcamp expected,
                        Bootcamp actual) {

                assertEquals(expected.getId(), actual.getId());
                assertEquals(expected.getName(), actual.getName());
                assertEquals(expected.getDescription(), actual.getDescription());
                assertEquals(expected.getStartDate(), actual.getStartDate());
                assertEquals(expected.getEndDate(), actual.getEndDate());
        }

}
