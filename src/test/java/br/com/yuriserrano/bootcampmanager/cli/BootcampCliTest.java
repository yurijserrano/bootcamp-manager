package br.com.yuriserrano.bootcampmanager.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.function.LongFunction;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.support.UnusedEnrollmentService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BootcampCliTest {

        private static final Clock FIXED_CLOCK = Clock.fixed(
                        Instant.parse("2026-11-16T15:00:00Z"),
                        ZoneId.of("America/Sao_Paulo"));

        private final BootcampService bootcampService = new BootcampService(
                        FIXED_CLOCK,
                        new InMemoryBootcampRepository());

        private static final DeveloperRegistration UNUSED_REGISTRATION = (name, email) -> {
                throw new AssertionError("Unexpected developer registration");
        };

        private static DeveloperLookup lookupById(
                        LongFunction<Optional<Developer>> findById) {

                return new DeveloperLookup() {

                        @Override
                        public Optional<Developer> findById(long id) {
                                return findById.apply(id);
                        }

                        @Override
                        public List<Developer> findByName(String name) {
                                throw new AssertionError("Unexpected name lookup");
                        }
                };
        }

        @Test
        void shouldExitWhenZeroIsSelected() {
                StringWriter output = new StringWriter();

                BootcampCli cli = new BootcampCli(
                                new StringReader("0\n"),
                                output,
                                lookupById(id -> Optional.empty()),
                                UNUSED_REGISTRATION,
                                bootcampService,
                                new UnusedEnrollmentService());

                cli.run();

                assertTrue(output.toString().contains("Goodbye!"));
                assertFalse(output.toString().contains("Invalid option."));
        }

        @Test
        void shouldRejectInvalidOptionAndContinue() {
                StringWriter output = new StringWriter();

                BootcampCli cli = new BootcampCli(
                                new StringReader("99\n0\n"),
                                output,
                                lookupById(id -> Optional.empty()),
                                UNUSED_REGISTRATION,
                                bootcampService,
                                new UnusedEnrollmentService());

                cli.run();

                assertTrue(output.toString().contains("Invalid option."));
                assertTrue(output.toString().contains("Goodbye!"));
        }

        @Test
        void shouldExitGracefullyWhenInputEnds() {
                StringWriter output = new StringWriter();

                BootcampCli cli = new BootcampCli(
                                new StringReader(""),
                                output,
                                lookupById(id -> Optional.empty()),
                                UNUSED_REGISTRATION,
                                bootcampService,
                                new UnusedEnrollmentService());

                cli.run();

                assertTrue(output.toString().contains("Choose an option:"));
                assertFalse(output.toString().contains("Goodbye!"));
        }

        @ParameterizedTest
        @ValueSource(strings = { "", "\u2003" })
        void shouldDisplayDeveloperWhenFound(String padding) {
                StringWriter output = new StringWriter();
                AtomicLong requestedId = new AtomicLong();

                DeveloperLookup lookup = lookupById(id -> {
                        requestedId.set(id);

                        return Optional.of(new Developer(
                                        7L, "Beatriz", "beatriz@example.com"));
                });

                BootcampCli cli = new BootcampCli(
                                new StringReader("1\n" + padding + "7" + padding + "\n0\n"),
                                output,
                                lookup,
                                UNUSED_REGISTRATION,
                                bootcampService,
                                new UnusedEnrollmentService());

                cli.run();

                assertEquals(7L, requestedId.get());
                assertTrue(output.toString().contains("ID:     7"));
                assertTrue(output.toString().contains("Name:   Beatriz"));
                assertTrue(output.toString().contains(
                                "Email:  beatriz@example.com"));
        }

        @Test
        void shouldReportMissingDeveloper() {
                StringWriter output = new StringWriter();

                BootcampCli cli = new BootcampCli(
                                new StringReader("1\n999\n0\n"),
                                output,
                                lookupById(id -> Optional.empty()),
                                UNUSED_REGISTRATION,
                                bootcampService,
                                new UnusedEnrollmentService());

                cli.run();

                assertTrue(output.toString().contains("Developer not found."));
                assertTrue(output.toString().contains("Goodbye!"));
        }

        @Test
        void shouldRejectInvalidIdsWithoutCallingLookup() {
                StringWriter output = new StringWriter();
                AtomicInteger calls = new AtomicInteger();

                DeveloperLookup lookup = lookupById(id -> {
                        calls.incrementAndGet();
                        return Optional.empty();
                });

                BootcampCli cli = new BootcampCli(
                                new StringReader(
                                                "1\nabc\n1\n0\n1\n-1\n1\n9223372036854775808\n0\n"),
                                output,
                                lookup,
                                UNUSED_REGISTRATION,
                                bootcampService,
                                new UnusedEnrollmentService());

                cli.run();

                assertEquals(0, calls.get());
                assertTrue(output.toString().contains("Invalid developer ID."));
                assertTrue(output.toString().contains("Goodbye!"));
        }

        @Test
        void shouldHandleLookupFailureWithoutExposingDetails() {
                StringWriter output = new StringWriter();

                DeveloperLookup lookup = lookupById(id -> {
                        throw new IllegalStateException("Sensitive database details");
                });

                BootcampCli cli = new BootcampCli(
                                new StringReader("1\n7\n0\n"),
                                output,
                                lookup,
                                UNUSED_REGISTRATION,
                                bootcampService,
                                new UnusedEnrollmentService());

                cli.run();

                assertTrue(output.toString().contains(
                                "Unable to retrieve developer."));
                assertFalse(output.toString().contains(
                                "Sensitive database details"));
                assertTrue(output.toString().contains("Goodbye!"));
        }

        @Test
        void shouldExitWhenInputEndsDuringDeveloperLookup() {
                StringWriter output = new StringWriter();

                BootcampCli cli = new BootcampCli(
                                new StringReader("1\n"),
                                output,
                                lookupById(id -> Optional.empty()),
                                UNUSED_REGISTRATION,
                                bootcampService,
                                new UnusedEnrollmentService());

                cli.run();

                assertTrue(output.toString().contains("Developer ID:"));
                assertFalse(output.toString().contains("Goodbye!"));
        }

        @Test
        void shouldRejectNullDependencies() {
                DeveloperLookup lookup = lookupById(id -> Optional.empty());

                assertThrows(NullPointerException.class,
                                () -> new BootcampCli(
                                                null,
                                                new StringWriter(),
                                                lookup,
                                                UNUSED_REGISTRATION,
                                                bootcampService,
                                                new UnusedEnrollmentService()));

                assertThrows(NullPointerException.class,
                                () -> new BootcampCli(
                                                new StringReader("0\n"),
                                                null,
                                                lookup,
                                                UNUSED_REGISTRATION,
                                                bootcampService,
                                                new UnusedEnrollmentService()));

                assertThrows(NullPointerException.class,
                                () -> new BootcampCli(
                                                new StringReader("0\n"),
                                                new StringWriter(),
                                                null,
                                                UNUSED_REGISTRATION,
                                                bootcampService,
                                                new UnusedEnrollmentService()));

                assertThrows(NullPointerException.class,
                                () -> new BootcampCli(
                                                new StringReader("0\n"),
                                                new StringWriter(),
                                                lookup,
                                                null,
                                                bootcampService,
                                                new UnusedEnrollmentService()));

                assertThrows(NullPointerException.class,
                                () -> new BootcampCli(
                                                new StringReader("0\n"),
                                                new StringWriter(),
                                                lookup,
                                                UNUSED_REGISTRATION,
                                                null,
                                                new UnusedEnrollmentService()));

                assertThrows(NullPointerException.class,
                                () -> new BootcampCli(
                                                new StringReader("0\n"),
                                                new StringWriter(),
                                                lookup,
                                                UNUSED_REGISTRATION,
                                                bootcampService,
                                                null));
        }

}
