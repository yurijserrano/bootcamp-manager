package br.com.yuriserrano.bootcampmanager.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class BootcampTest {

        private static final LocalDate START_DATE = LocalDate.of(2026, 11, 14);
        private static final LocalDate END_DATE = LocalDate.of(2026, 12, 14);

        private Bootcamp createBootcamp() {
                return new Bootcamp(
                                1L, "Java Developer", "Java Training", START_DATE, END_DATE);
        }

        @Test
        void shouldCreateBootcampWithValidData() {
                Bootcamp bootcamp = new Bootcamp(
                                42L, "  Java Developer  ", "  Java training  ",
                                START_DATE, END_DATE);

                assertEquals(42L, bootcamp.getId());
                assertEquals("Java Developer", bootcamp.getName());
                assertEquals("Java training", bootcamp.getDescription());
                assertEquals(START_DATE, bootcamp.getStartDate());
                assertEquals(END_DATE, bootcamp.getEndDate());
        }

        @Test
        void shouldRejectNonPositiveId() {
                assertThrows(IllegalArgumentException.class,
                                () -> new Bootcamp(0L, "Java", "Training", START_DATE, END_DATE));

                assertThrows(IllegalArgumentException.class,
                                () -> new Bootcamp(-1L, "Java", "Training", START_DATE, END_DATE));
        }

        @Test
        void shouldRejectNullOrBlankName() {
                assertThrows(IllegalArgumentException.class,
                                () -> new Bootcamp(1L, null, "Training", START_DATE, END_DATE));

                assertThrows(IllegalArgumentException.class,
                                () -> new Bootcamp(1L, "", "Training", START_DATE, END_DATE));

                assertThrows(IllegalArgumentException.class,
                                () -> new Bootcamp(1L, "  ", "Training", START_DATE, END_DATE));
        }

        @Test
        void shouldRejectNullOrBlankDescription() {
                assertThrows(IllegalArgumentException.class,
                                () -> new Bootcamp(1L, "Java", null, START_DATE, END_DATE));

                assertThrows(IllegalArgumentException.class,
                                () -> new Bootcamp(1L, "Java", "", START_DATE, END_DATE));

                assertThrows(IllegalArgumentException.class,
                                () -> new Bootcamp(1L, "Java", "  ", START_DATE, END_DATE));
        }

        @Test
        void shouldRejectNullDates() {
                assertThrows(IllegalArgumentException.class,
                                () -> new Bootcamp(1L, "Java", "Training", null, END_DATE));

                assertThrows(IllegalArgumentException.class,
                                () -> new Bootcamp(1L, "Java", "Training", START_DATE, null));
        }

        @Test
        void shouldRejectEndDateBeforeStartDate() {
                assertThrows(IllegalArgumentException.class,
                                () -> new Bootcamp(1L, "Java", "Training", END_DATE, START_DATE));
        }

        @Test
        void shouldAllowSameStartAndEndDate() {
                Bootcamp bootcamp = new Bootcamp(
                                1L, "Java", "One-day training", START_DATE, START_DATE);

                assertEquals(START_DATE, bootcamp.getEndDate());
        }

        @Test
        void shouldStartWithNoContents() {
                Bootcamp bootcamp = createBootcamp();

                assertTrue(bootcamp.getContents().isEmpty());
        }

        @Test
        void shouldReturnZeroAvailableXpForEmptyCatalog() {
                Bootcamp bootcamp = createBootcamp();

                assertEquals(0L, bootcamp.getTotalAvailableXp());
        }

        @Test
        void shouldCalculateAvailableXpForCourses() {
                Bootcamp bootcamp = createBootcamp();

                bootcamp.addContent(new Course(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                bootcamp.addContent(new Course(
                                2L,
                                "Java OOP",
                                "Object-oriented programming",
                                12));

                assertEquals(200L, bootcamp.getTotalAvailableXp());
        }

        @Test
        void shouldCalculateAvailableXpForMentorships() {
                Bootcamp bootcamp = createBootcamp();

                bootcamp.addContent(new Mentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                START_DATE));

                bootcamp.addContent(new Mentorship(
                                2L,
                                "Code Review",
                                "Review exercises",
                                END_DATE));

                assertEquals(60L, bootcamp.getTotalAvailableXp());
        }

        @Test
        void shouldCalculateAvailableXpForMixedCatalog() {
                Bootcamp bootcamp = createBootcamp();

                bootcamp.addContent(new Course(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                bootcamp.addContent(new Mentorship(
                                2L,
                                "Career Guidance",
                                "Career mentoring",
                                START_DATE));

                bootcamp.addContent(new Course(
                                3L,
                                "Java OOP",
                                "Object-oriented programming",
                                12));

                assertEquals(230L, bootcamp.getTotalAvailableXp());
        }

        @Test
        void shouldPreserveAvailableXpWhenCatalogIsLocked() {
                Bootcamp bootcamp = createBootcamp();

                bootcamp.addContent(new Course(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                bootcamp.addContent(new Mentorship(
                                2L,
                                "Career Guidance",
                                "Career mentoring",
                                START_DATE));

                assertEquals(110L, bootcamp.getTotalAvailableXp());

                bootcamp.lockContents();

                assertTrue(bootcamp.isContentsLocked());
                assertEquals(110L, bootcamp.getTotalAvailableXp());
        }

        @Test
        void shouldCalculateAvailableXpBeyondIntegerMaxValue() {
                Bootcamp bootcamp = createBootcamp();

                int maximumDuration = Integer.MAX_VALUE / 10;

                bootcamp.addContent(new Course(
                                1L,
                                "Java Fundamentals",
                                "Java fundamentals training",
                                maximumDuration));

                bootcamp.addContent(new Course(
                                2L,
                                "Advanced Java",
                                "Advanced Java training",
                                maximumDuration));

                assertEquals(
                                4_294_967_280L,
                                bootcamp.getTotalAvailableXp());
        }

        @Test
        void shouldUpdateAvailableXpAsContentsAreAdded() {
                Bootcamp bootcamp = createBootcamp();

                assertEquals(0L, bootcamp.getTotalAvailableXp());

                bootcamp.addContent(new Course(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                assertEquals(80L, bootcamp.getTotalAvailableXp());

                bootcamp.addContent(new Mentorship(
                                2L,
                                "Career Guidance",
                                "Career mentoring",
                                START_DATE));

                assertEquals(110L, bootcamp.getTotalAvailableXp());

                bootcamp.addContent(new Course(
                                3L,
                                "Java OOP",
                                "Object-oriented programming",
                                12));

                assertEquals(230L, bootcamp.getTotalAvailableXp());
        }

        @Test
        void shouldPreserveContentInsertionOrder() {
                Bootcamp bootcamp = createBootcamp();

                Course course = new Course(
                                10L, "Java", "Java Fundamentals", 8);

                Mentorship mentorship = new Mentorship(
                                20L, "Java Mentorship", "Java Q&A", START_DATE);

                bootcamp.addContent(course);
                bootcamp.addContent(mentorship);

                assertEquals(
                                List.of(course, mentorship),
                                bootcamp.getContents());
        }

        @Test
        void shouldValidateMentorshipDateIndependently() {
                Bootcamp bootcamp = createBootcamp();

                bootcamp.validateMentorshipDate(START_DATE);
                bootcamp.validateMentorshipDate(START_DATE.plusDays(10));
                bootcamp.validateMentorshipDate(END_DATE);

                IllegalArgumentException nullDate = assertThrows(
                                IllegalArgumentException.class,
                                () -> bootcamp.validateMentorshipDate(null));

                assertEquals(
                                "Mentorship date cannot be null",
                                nullDate.getMessage());

                for (LocalDate invalidDate : List.of(
                                START_DATE.minusDays(1),
                                END_DATE.plusDays(1))) {

                        IllegalArgumentException exception = assertThrows(
                                        IllegalArgumentException.class,
                                        () -> bootcamp.validateMentorshipDate(invalidDate));

                        assertEquals(
                                        "Mentorship date must be within the bootcamp period",
                                        exception.getMessage());
                }

                assertTrue(bootcamp.getContents().isEmpty());
                assertFalse(bootcamp.isContentsLocked());
        }

        @Test
        void shouldRejectMentorshipBeforeBootcampStartDate() {
                Bootcamp bootcamp = createBootcamp();

                Course existing = new Course(
                                1L, "Java Basics", "Introduction to Java", 8);

                bootcamp.addContent(existing);

                Mentorship mentorship = new Mentorship(
                                2L,
                                "Career Guidance",
                                "Career mentoring",
                                START_DATE.minusDays(1));

                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> bootcamp.addContent(mentorship));

                assertEquals(
                                "Mentorship date must be within the bootcamp period",
                                exception.getMessage());

                assertEquals(List.of(existing), bootcamp.getContents());
        }

        @Test
        void shouldRejectMentorshipAfterBootcampEndDate() {
                Bootcamp bootcamp = createBootcamp();

                Course existing = new Course(
                                1L, "Java Basics", "Introduction to Java", 8);

                bootcamp.addContent(existing);

                Mentorship mentorship = new Mentorship(
                                2L,
                                "Career Guidance",
                                "Career mentoring",
                                END_DATE.plusDays(1));

                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> bootcamp.addContent(mentorship));

                assertEquals(
                                "Mentorship date must be within the bootcamp period",
                                exception.getMessage());

                assertEquals(List.of(existing), bootcamp.getContents());
        }

        @Test
        void shouldAllowMentorshipOnBootcampStartDate() {
                Bootcamp bootcamp = createBootcamp();

                Mentorship mentorship = new Mentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                START_DATE);

                bootcamp.addContent(mentorship);

                assertEquals(List.of(mentorship), bootcamp.getContents());
        }

        @Test
        void shouldAllowMentorshipWithinBootcampPeriod() {
                Bootcamp bootcamp = createBootcamp();

                LocalDate date = START_DATE.plusDays(10);

                Mentorship first = new Mentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                date);

                Mentorship second = new Mentorship(
                                2L,
                                "Code Review",
                                "Review exercises",
                                date);

                bootcamp.addContent(first);
                bootcamp.addContent(second);

                assertEquals(
                                List.of(first, second),
                                bootcamp.getContents());
        }

        @Test
        void shouldAllowMentorshipOnBootcampEndDate() {
                Bootcamp bootcamp = createBootcamp();

                Mentorship mentorship = new Mentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                END_DATE);

                bootcamp.addContent(mentorship);

                assertEquals(List.of(mentorship), bootcamp.getContents());
        }

        @Test
        void shouldAllowMentorshipInSingleDayBootcamp() {
                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Workshop",
                                "One-day training",
                                START_DATE,
                                START_DATE);

                Mentorship mentorship = new Mentorship(
                                1L,
                                "Java Q&A",
                                "Java mentoring",
                                START_DATE);

                bootcamp.addContent(mentorship);

                assertEquals(List.of(mentorship), bootcamp.getContents());
        }

        @Test
        void shouldRejectNullContent() {
                Bootcamp bootcamp = createBootcamp();

                assertThrows(IllegalArgumentException.class,
                                () -> bootcamp.addContent(null));
        }

        @Test
        void shouldRejectDuplicateContentId() {
                Bootcamp bootcamp = createBootcamp();

                Course course = new Course(
                                10L, "Java", "Java Fundamentals", 8);

                Mentorship mentorship = new Mentorship(
                                10L, "Java Mentorship", "Java Q&A", START_DATE);

                bootcamp.addContent(course);

                assertThrows(IllegalArgumentException.class,
                                () -> bootcamp.addContent(mentorship));

                assertEquals(List.of(course), bootcamp.getContents());
        }

        @Test
        void shouldReturnUnmodifiableContentSnapshot() {
                Bootcamp bootcamp = createBootcamp();

                List<Content> snapshot = bootcamp.getContents();

                Course course = new Course(
                                10L, "Java", "Java Fundamentals", 8);

                assertThrows(UnsupportedOperationException.class,
                                () -> snapshot.add(course));

                bootcamp.addContent(course);

                assertTrue(snapshot.isEmpty());
                assertEquals(List.of(course), bootcamp.getContents());
        }

        @Test
        void shouldExposeContentCatalogLockState() {
                Bootcamp bootcamp = createBootcamp();

                assertFalse(bootcamp.isContentsLocked());

                bootcamp.lockContents();

                assertTrue(bootcamp.isContentsLocked());
        }
}
