package br.com.yuriserrano.bootcampmanager.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;

class InMemoryBootcampRepositoryTest {

        private static final LocalDate START_DATE = LocalDate.of(2027, 1, 10);

        private static final LocalDate END_DATE = LocalDate.of(2027, 2, 10);

        @Test
        void shouldGenerateIdsAfterExplicitlyAssignedIds() {

                InMemoryBootcampRepository repository = new InMemoryBootcampRepository();

                repository.insert(new Bootcamp(
                                20L, "Existing", "Existing Training",
                                START_DATE, END_DATE));

                Bootcamp first = repository.create(
                                "  Java Bootcamp  ",
                                "  Java Training  ",
                                START_DATE,
                                END_DATE);

                Bootcamp second = repository.create(
                                "Spring Boot",
                                "Backend Training",
                                START_DATE,
                                END_DATE);

                assertEquals(21L, first.getId());
                assertEquals(22L, second.getId());

                assertEquals("Java Bootcamp", first.getName());
                assertEquals("Java Training", first.getDescription());

                assertEquals(
                                List.of(20L, 21L, 22L),
                                repository.findAll().stream()
                                                .map(Bootcamp::getId)
                                                .toList());
        }

        @Test
        void shouldRejectInvalidDetailsWithoutConsumingId() {

                InMemoryBootcampRepository repository = new InMemoryBootcampRepository();

                assertThrows(IllegalArgumentException.class,
                                () -> repository.create(
                                                "   ",
                                                "Training",
                                                START_DATE,
                                                END_DATE));

                assertTrue(repository.findAll().isEmpty());

                Bootcamp valid = repository.create(
                                "Java Bootcamp",
                                "Java Training",
                                START_DATE,
                                END_DATE);

                assertEquals(1L, valid.getId());
        }

        @Test
        void shouldRejectGeneratedIdWhenMaximumIdIsReached() {

                InMemoryBootcampRepository repository = new InMemoryBootcampRepository();

                repository.insert(new Bootcamp(
                                Long.MAX_VALUE,
                                "Existing",
                                "Existing Training",
                                START_DATE,
                                END_DATE));

                assertThrows(IllegalStateException.class,
                                () -> repository.create(
                                                "Java Bootcamp",
                                                "Java Training",
                                                START_DATE,
                                                END_DATE));

                assertEquals(1, repository.findAll().size());
        }

        @Test
        void shouldAppendMentorshipsWithIndependentIdsPerBootcamp() {

                BootcampRepository repository = new InMemoryBootcampRepository();

                repository.insert(new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE));

                repository.insert(new Bootcamp(
                                2L, "Spring Boot", "Backend Training",
                                START_DATE, END_DATE));

                LocalDate date = START_DATE.plusDays(10);

                Mentorship first = repository.addMentorship(
                                1L, " Career Guidance ", " Career mentoring ", date);

                Course course = repository.addCourse(
                                1L, "Java Basics", "Introduction", 8);

                Mentorship second = repository.addMentorship(
                                1L, "Code Review", "Review exercises", date);

                Mentorship independent = repository.addMentorship(
                                2L, "Spring Q&A", "Spring mentoring", date);

                assertEquals(1L, first.getId());
                assertEquals(2L, course.getId());
                assertEquals(3L, second.getId());
                assertEquals(1L, independent.getId());

                List<Content> contents = repository.findById(1L)
                                .orElseThrow()
                                .getContents();

                assertEquals(
                                List.of(1L, 2L, 3L),
                                contents.stream()
                                                .map(Content::getId)
                                                .toList());

                Mentorship restored = assertInstanceOf(
                                Mentorship.class, contents.get(0));

                assertEquals("Career Guidance", restored.getTitle());
                assertEquals("Career mentoring", restored.getDescription());
                assertEquals(date, restored.getDate());
                assertEquals(30, restored.calculateXp());

                assertInstanceOf(Course.class, contents.get(1));
                assertInstanceOf(Mentorship.class, contents.get(2));

                assertEquals(
                                List.of(1L),
                                repository.findById(2L).orElseThrow()
                                                .getContents().stream()
                                                .map(Content::getId)
                                                .toList());
        }

        @Test
        void shouldRejectInvalidMentorshipWithoutConsumingId() {

                BootcampRepository repository = new InMemoryBootcampRepository();

                repository.insert(new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE));

                LocalDate date = START_DATE.plusDays(10);

                for (long bootcampId : List.of(-1L, 0L, 999L)) {
                        assertThrows(
                                        IllegalArgumentException.class,
                                        () -> repository.addMentorship(
                                                        bootcampId,
                                                        "Career Guidance",
                                                        "Career mentoring",
                                                        date));
                }

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addMentorship(
                                                1L, " ", "Career mentoring", date));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addMentorship(
                                                1L, "Career Guidance", " ", date));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addMentorship(
                                                1L, "Career Guidance", "Career mentoring", null));

                assertTrue(
                                repository.findById(1L).orElseThrow()
                                                .getContents().isEmpty());

                Mentorship valid = repository.addMentorship(
                                1L, "Career Guidance", "Career mentoring", date);

                assertEquals(1L, valid.getId());
        }

        @Test
        void shouldRejectMentorshipAdditionToLockedCatalog() {

                BootcampRepository repository = new InMemoryBootcampRepository();

                Bootcamp bootcamp = new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE);

                bootcamp.addContent(new Course(
                                1L, "Java Basics", "Introduction", 8));

                bootcamp.lockContents();

                repository.insert(bootcamp);

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> repository.addMentorship(
                                                1L,
                                                "Career Guidance",
                                                "Career mentoring",
                                                START_DATE.plusDays(10)));

                assertEquals(
                                "Cannot add content after enrollment has started",
                                exception.getMessage());

                Bootcamp restored = repository.findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());
                assertEquals(1, restored.getContents().size());

                Course existing = assertInstanceOf(
                                Course.class, restored.getContents().get(0));

                assertEquals(1L, existing.getId());
                assertEquals("Java Basics", existing.getTitle());
                assertEquals(8, existing.getDurationHours());
        }

        @Test
        void shouldAppendCoursesWithIndependentIdsPerBootcamp() {
                BootcampRepository repository = new InMemoryBootcampRepository();

                repository.insert(new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE));

                repository.insert(new Bootcamp(
                                2L, "Spring Boot", "Backend Training",
                                START_DATE, END_DATE));

                Course first = repository.addCourse(
                                1L, " Java Basics ", " Introduction ", 8);

                Course second = repository.addCourse(
                                1L, "Java OOP", "OOP Training", 12);

                Course third = repository.addCourse(
                                2L, "Spring Basics", "Introduction", 10);

                assertEquals(1L, first.getId());
                assertEquals(2L, second.getId());
                assertEquals(1L, third.getId());

                assertEquals("Java Basics", first.getTitle());
                assertEquals("Introduction", first.getDescription());
                assertEquals(8, first.getDurationHours());
                assertEquals(80, first.calculateXp());

                assertEquals(
                                List.of(1L, 2L),
                                repository.findById(1L).orElseThrow()
                                                .getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(
                                List.of("Java Basics", "Java OOP"),
                                repository.findById(1L).orElseThrow()
                                                .getContents().stream()
                                                .map(Content::getTitle)
                                                .toList());

                assertEquals(
                                List.of("Spring Basics"),
                                repository.findById(2L).orElseThrow()
                                                .getContents().stream()
                                                .map(Content::getTitle)
                                                .toList());
        }

        @Test
        void shouldAppendCourseAfterHighestExistingContentId() {
                BootcampRepository repository = new InMemoryBootcampRepository();

                Bootcamp bootcamp = new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE);

                bootcamp.addContent(new Mentorship(
                                30L,
                                "Career Guidance",
                                "Career mentoring",
                                START_DATE.plusDays(10)));

                bootcamp.addContent(new Course(
                                10L, "Java Basics", "Introduction", 8));

                repository.insert(bootcamp);

                Course added = repository.addCourse(
                                1L, "Java OOP", "OOP Training", 12);

                assertEquals(31L, added.getId());

                assertEquals(
                                List.of(30L, 10L, 31L),
                                repository.findById(1L).orElseThrow()
                                                .getContents().stream()
                                                .map(Content::getId)
                                                .toList());
        }

        @Test
        void shouldRejectInvalidCourseAdditionWithoutConsumingId() {
                BootcampRepository repository = new InMemoryBootcampRepository();

                repository.insert(new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addCourse(
                                                0L, "Java Basics", "Introduction", 8));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addCourse(
                                                999L, "Java Basics", "Introduction", 8));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addCourse(
                                                1L, " ", "Introduction", 8));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addCourse(
                                                1L, "Java Basics", "Introduction", 0));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addCourse(
                                                1L, "Java Basics", "Introduction", 214_748_365));

                assertTrue(
                                repository.findById(1L).orElseThrow()
                                                .getContents().isEmpty());

                Course valid = repository.addCourse(
                                1L, "Java Basics", "Introduction", 8);

                assertEquals(1L, valid.getId());
        }

        @Test
        void shouldRejectCourseAdditionToLockedCatalog() {
                BootcampRepository repository = new InMemoryBootcampRepository();

                Bootcamp bootcamp = new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE);

                bootcamp.addContent(new Course(
                                1L, "Java Basics", "Introduction", 8));

                bootcamp.lockContents();

                repository.insert(bootcamp);

                assertThrows(
                                IllegalStateException.class,
                                () -> repository.addCourse(
                                                1L, "Java OOP", "OOP Training", 12));

                Bootcamp restored = repository.findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());

                assertEquals(
                                List.of(1L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());
        }

        @Test
        void shouldRejectCourseAdditionWhenContentIdsAreExhausted() {
                BootcampRepository repository = new InMemoryBootcampRepository();

                Bootcamp bootcamp = new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE);

                bootcamp.addContent(new Course(
                                Long.MAX_VALUE,
                                "Java Basics",
                                "Introduction",
                                8));

                repository.insert(bootcamp);

                assertThrows(
                                IllegalStateException.class,
                                () -> repository.addCourse(
                                                1L, "Java OOP", "OOP Training", 12));

                assertEquals(
                                List.of(Long.MAX_VALUE),
                                repository.findById(1L).orElseThrow()
                                                .getContents().stream()
                                                .map(Content::getId)
                                                .toList());
        }

}
