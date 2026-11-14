package br.com.yuriserrano.bootcampmanager.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class BootcampTest {

    private static final LocalDate START_DATE = LocalDate.of(2026, 11, 14);
    private static final LocalDate END_DATE = LocalDate.of(2026, 12, 14);

    @Test
    void shouldCreateBootcampWithValidData() {
        Bootcamp bootcamp = new Bootcamp(
            42L, "  Java Developer  ", "  Java training  ",
            START_DATE, END_DATE
        );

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
            1L, "Java", "One-day training", START_DATE, START_DATE
        );

        assertEquals(START_DATE, bootcamp.getEndDate());
    }
}
