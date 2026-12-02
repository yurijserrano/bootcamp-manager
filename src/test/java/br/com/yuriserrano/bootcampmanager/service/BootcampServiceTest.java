package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import java.util.List;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.repository.BootcampRepository;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;

import org.junit.jupiter.api.Test;

class BootcampServiceTest {

        private static final Clock FIXED_CLOCK = Clock.fixed(
                        Instant.parse("2026-11-16T15:00:00Z"),
                        ZoneId.of("America/Sao_Paulo"));

        private final BootcampService service = new BootcampService(FIXED_CLOCK);

        @Test
        void shouldAllowBootcampStartingToday() {
                LocalDate today = LocalDate.of(2026, 11, 16);

                Bootcamp bootcamp = service.scheduleBootcamp(
                                1L, "Java Developer", "Java Training",
                                today, today.plusDays(30));

                assertEquals(today, bootcamp.getStartDate());
                assertSame(bootcamp, service.findById(1L).orElseThrow());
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
                                () -> new BootcampService(null));
        }

        @Test
        void shouldRejectDuplicateBootcampId() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                Bootcamp registered = service.scheduleBootcamp(
                                1L, "Java Developer", "Java Training",
                                startDate, startDate.plusDays(30));

                assertThrows(IllegalArgumentException.class,
                                () -> service.scheduleBootcamp(1L, "Advanced Java", "Advanced Training",
                                                startDate, startDate.plusDays(60)));

                assertSame(registered, service.findById(1L).orElseThrow());
                assertEquals(1, service.getBootcamps().size());
        }

        @Test
        void shouldReturnEmptyWhenBootcampIdIsNotFound() {
                assertTrue(service.findById(999L).isEmpty());
        }

        @Test
        void shouldReturnUnmodifiableBootcampSnapshotInAscendingIdOrder() {
                LocalDate startDate = LocalDate.of(2026, 12, 1);

                Bootcamp first = service.scheduleBootcamp(
                                20L, "Java", "Java Training",
                                startDate, startDate.plusDays(30));

                Bootcamp second = service.scheduleBootcamp(
                                3L, "Python", "Python Training",
                                startDate, startDate.plusDays(30));

                List<Bootcamp> snapshot = service.getBootcamps();

                Bootcamp third = service.scheduleBootcamp(
                                10L, "Kotlin", "Kotlin Training",
                                startDate, startDate.plusDays(30));

                assertEquals(List.of(second, first), snapshot);

                assertThrows(UnsupportedOperationException.class,
                                () -> snapshot.add(third));

                assertEquals(
                                List.of(second, third, first),
                                service.getBootcamps());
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

                assertSame(
                                bootcamp,
                                repository.findById(42L).orElseThrow());

                assertEquals(
                                List.of(bootcamp),
                                injectedService.getBootcamps());
        }
}
