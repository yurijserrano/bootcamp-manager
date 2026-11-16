package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;

import org.junit.jupiter.api.Test;

class BootcampServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
        Instant.parse("2026-11-16T15:00:00Z"),
        ZoneId.of("America/Sao_Paulo")
    );

    private final BootcampService service = new BootcampService(FIXED_CLOCK);

    @Test
    void shouldAllowBootcampStartingToday() {
        LocalDate today = LocalDate.of(2026, 11, 16);

        Bootcamp bootcamp = service.scheduleBootcamp(
            1L, "Java Developer", "Java Training",
            today, today.plusDays(30)
        );

        assertEquals(today, bootcamp.getStartDate());
    }

    @Test
    void shouldAllowBootcampStartingInFuture() {
        LocalDate startDate = LocalDate.of(2026, 12, 1);

        Bootcamp bootcamp = service.scheduleBootcamp(
            1L, "Java Developer", "Java Training",
            startDate, startDate.plusDays(30)
        );

        assertEquals(startDate, bootcamp.getStartDate());
    }

    @Test
    void shouldRejectBootcampStartingInPast() {
        LocalDate startDate = LocalDate.of(2026, 11, 14);

        assertThrows(IllegalArgumentException.class,
            () -> service.scheduleBootcamp(
                1L, "Java Developer", "Java Training",
                startDate, startDate.plusDays(30)));
    }

    @Test
    void shouldRejectNullClock() {
        assertThrows(NullPointerException.class,
            () -> new BootcampService(null));
    }
}
