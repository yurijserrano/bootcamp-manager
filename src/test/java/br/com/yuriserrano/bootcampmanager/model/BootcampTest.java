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
