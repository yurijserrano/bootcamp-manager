package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteBootcampDao;
import br.com.yuriserrano.bootcampmanager.repository.SqliteBootcampRepository;

class SqliteBootcampServiceTest {

        private static final Clock FIXED_CLOCK = Clock.fixed(
                        Instant.parse("2026-11-16T15:00:00Z"),
                        ZoneId.of("America/Sao_Paulo"));

        @TempDir
        Path tempDir;

        private SqliteConnectionFactory createFactory() {
                return new SqliteConnectionFactory(
                                tempDir.resolve("bootcamp-service-test.db"));
        }

        private BootcampService createService() {
                return new BootcampService(
                                FIXED_CLOCK,
                                new SqliteBootcampRepository(
                                                new SqliteBootcampDao(createFactory())));
        }

        @Test
        void shouldPersistScheduledBootcampAcrossServiceInstances()
                        throws Exception {

                new SqliteSchemaMigrator(createFactory()).migrate();

                BootcampService firstService = createService();

                LocalDate startDate = LocalDate.of(2026, 12, 1);
                LocalDate endDate = startDate.plusDays(30);

                Bootcamp registered = firstService.scheduleBootcamp(
                                20L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                endDate);

                BootcampService reopenedService = createService();

                Bootcamp restored = reopenedService
                                .findById(registered.getId())
                                .orElseThrow();

                assertEquals(20L, restored.getId());
                assertEquals("Java Developer", restored.getName());
                assertEquals("Java Training", restored.getDescription());
                assertEquals(startDate, restored.getStartDate());
                assertEquals(endDate, restored.getEndDate());

                List<Bootcamp> bootcamps = reopenedService.getBootcamps();

                assertEquals(1, bootcamps.size());
                assertEquals(20L, bootcamps.get(0).getId());
        }

        @Test
        void shouldRejectPastDateWithoutPersistingBootcamp()
                        throws Exception {

                new SqliteSchemaMigrator(createFactory()).migrate();

                BootcampService service = createService();

                LocalDate pastDate = LocalDate.of(2026, 11, 15);

                assertThrows(IllegalArgumentException.class,
                                () -> service.scheduleBootcamp(
                                                1L,
                                                "Java Developer",
                                                "Java Training",
                                                pastDate,
                                                pastDate.plusDays(30)));

                BootcampService reopenedService = createService();

                assertTrue(reopenedService.findById(1L).isEmpty());
                assertTrue(reopenedService.getBootcamps().isEmpty());
        }

        @Test
        void shouldScheduleWithGeneratedIdsAcrossServiceInstances()
                        throws Exception {

                new SqliteSchemaMigrator(createFactory()).migrate();

                BootcampService service = createService();

                LocalDate startDate = LocalDate.of(2026, 12, 1);
                LocalDate endDate = startDate.plusDays(30);

                service.scheduleBootcamp(
                                20L,
                                "Existing",
                                "Existing Training",
                                startDate,
                                endDate);

                Bootcamp first = service.scheduleBootcamp(
                                "Java Developer",
                                "Java Training",
                                startDate,
                                endDate);

                Bootcamp second = createService().scheduleBootcamp(
                                "Spring Boot",
                                "Backend Training",
                                startDate,
                                endDate);

                assertEquals(21L, first.getId());
                assertEquals(22L, second.getId());

                assertEquals(
                                List.of(20L, 21L, 22L),
                                createService().getBootcamps().stream()
                                                .map(Bootcamp::getId)
                                                .toList());
        }

        @Test
        void shouldRejectPastDateWithoutAutomaticInsertion()
                        throws Exception {

                new SqliteSchemaMigrator(createFactory()).migrate();

                BootcampService service = createService();

                LocalDate pastDate = LocalDate.of(2026, 11, 15);

                assertThrows(IllegalArgumentException.class,
                                () -> service.scheduleBootcamp(
                                                "Java Developer",
                                                "Java Training",
                                                pastDate,
                                                pastDate.plusDays(30)));

                assertTrue(createService().getBootcamps().isEmpty());

                LocalDate validDate = LocalDate.of(2026, 12, 1);

                Bootcamp created = createService().scheduleBootcamp(
                                "Java Developer",
                                "Java Training",
                                validDate,
                                validDate.plusDays(30));

                assertEquals(1L, created.getId());
        }

        @Test
        void shouldRejectInvalidDetailsWithoutConsumingGeneratedId()
                        throws Exception {

                new SqliteSchemaMigrator(createFactory()).migrate();

                BootcampService service = createService();

                LocalDate startDate = LocalDate.of(2026, 12, 1);
                LocalDate endDate = startDate.plusDays(30);

                assertThrows(IllegalArgumentException.class,
                                () -> service.scheduleBootcamp(
                                                "   ",
                                                "Java Training",
                                                startDate,
                                                endDate));

                assertTrue(createService().getBootcamps().isEmpty());

                Bootcamp valid = createService().scheduleBootcamp(
                                "Java Developer",
                                "Java Training",
                                startDate,
                                endDate);

                assertEquals(1L, valid.getId());
                assertEquals(
                                "Java Developer",
                                createService().findById(1L).orElseThrow().getName());
        }

        @Test
        void shouldPersistAddedMentorshipsAcrossServiceInstances()
                        throws Exception {

                new SqliteSchemaMigrator(createFactory()).migrate();

                BootcampService firstService = createService();

                LocalDate startDate = LocalDate.of(2026, 12, 1);

                Bootcamp registered = firstService.scheduleBootcamp(
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusDays(30));

                long bootcampId = registered.getId();

                LocalDate firstDate = startDate.plusDays(10);
                LocalDate secondDate = startDate.plusDays(20);

                Mentorship first = firstService.addMentorship(
                                bootcampId,
                                " Career Guidance ",
                                " Career mentoring ",
                                firstDate);

                BootcampService reopenedService = createService();

                Course course = reopenedService.addCourse(
                                bootcampId,
                                "Java Basics",
                                "Introduction to Java",
                                8);

                Mentorship second = reopenedService.addMentorship(
                                bootcampId,
                                "Code Review",
                                "Review exercises",
                                secondDate);

                assertEquals(1L, first.getId());
                assertEquals(2L, course.getId());
                assertEquals(3L, second.getId());

                Bootcamp restored = createService()
                                .findById(bootcampId)
                                .orElseThrow();

                assertEquals(
                                List.of(1L, 2L, 3L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                Mentorship restoredFirst = assertInstanceOf(
                                Mentorship.class,
                                restored.getContents().get(0));

                Course restoredCourse = assertInstanceOf(
                                Course.class,
                                restored.getContents().get(1));

                Mentorship restoredSecond = assertInstanceOf(
                                Mentorship.class,
                                restored.getContents().get(2));

                assertEquals("Career Guidance", restoredFirst.getTitle());
                assertEquals("Career mentoring", restoredFirst.getDescription());
                assertEquals(firstDate, restoredFirst.getDate());
                assertEquals(30, restoredFirst.calculateXp());

                assertEquals("Java Basics", restoredCourse.getTitle());
                assertEquals("Introduction to Java", restoredCourse.getDescription());
                assertEquals(8, restoredCourse.getDurationHours());
                assertEquals(80, restoredCourse.calculateXp());

                assertEquals("Code Review", restoredSecond.getTitle());
                assertEquals("Review exercises", restoredSecond.getDescription());
                assertEquals(secondDate, restoredSecond.getDate());
                assertEquals(30, restoredSecond.calculateXp());
        }

        @Test
        void shouldPersistAddedCoursesAcrossServiceInstances()
                        throws Exception {

                new SqliteSchemaMigrator(createFactory()).migrate();

                BootcampService firstService = createService();

                LocalDate startDate = LocalDate.of(2026, 12, 1);

                Bootcamp registered = firstService.scheduleBootcamp(
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusDays(30));

                Course first = firstService.addCourse(
                                registered.getId(),
                                "Java Basics",
                                "Introduction to Java",
                                8);

                BootcampService reopenedService = createService();

                Course second = reopenedService.addCourse(
                                registered.getId(),
                                "Java OOP",
                                "Object-oriented programming",
                                12);

                assertEquals(1L, first.getId());
                assertEquals(2L, second.getId());

                Bootcamp restored = createService()
                                .findById(registered.getId())
                                .orElseThrow();

                assertEquals(
                                List.of(1L, 2L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                Course restoredFirst = assertInstanceOf(
                                Course.class, restored.getContents().get(0));

                Course restoredSecond = assertInstanceOf(
                                Course.class, restored.getContents().get(1));

                assertEquals("Java Basics", restoredFirst.getTitle());
                assertEquals("Introduction to Java",
                                restoredFirst.getDescription());
                assertEquals(8, restoredFirst.getDurationHours());
                assertEquals(80, restoredFirst.calculateXp());

                assertEquals("Java OOP", restoredSecond.getTitle());
                assertEquals("Object-oriented programming",
                                restoredSecond.getDescription());
                assertEquals(12, restoredSecond.getDurationHours());
                assertEquals(120, restoredSecond.calculateXp());
        }

}
