package br.com.yuriserrano.bootcampmanager.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class MentorshipTest {

    @Test
    void shouldRejectNullDate() {
        assertThrows(IllegalArgumentException.class,
                () -> new Mentorship(
                        1L, "Java Mentorship", "Java Q&A", null));
    }

    @Test
    void shouldPreserveMentorshipDate() {
        LocalDate date = LocalDate.of(2026, 11, 20);

        Mentorship mentorship = new Mentorship(
                1L, "Java Mentorship", "Java Q&A", date);

        assertEquals(date, mentorship.getDate());
    }

    @Test
    void shouldAwardFixedXp() {
        Mentorship mentorship = new Mentorship(
                1L,
                "Java Mentorship",
                "Java Q&A",
                LocalDate.of(2026, 11, 20));

        assertEquals(30, mentorship.calculateXp());
    }
}
