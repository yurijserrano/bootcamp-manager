package br.com.yuriserrano.bootcampmanager.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.support.UnusedEnrollmentService;

class BootcampCliRegistrationTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-11-16T15:00:00Z"),
            ZoneId.of("America/Sao_Paulo"));

    private final BootcampService bootcampService = new BootcampService(
            FIXED_CLOCK,
            new InMemoryBootcampRepository());

    @Test
    void shouldRegisterAndDisplayGeneratedId() {
        StringWriter output = new StringWriter();

        DeveloperRegistration registration = (name, email) -> {
            assertEquals("João Silva", name);
            assertEquals("joao@example.com", email);

            return new Developer(42L, name, email);
        };

        createCli(
                "3\n João Silva \n joao@example.com \n0\n",
                output, registration).run();

        String result = output.toString();

        assertTrue(result.contains("Developer registered successfully."));
        assertTrue(result.contains("ID:     42"));
        assertTrue(result.contains("Name:   João Silva"));
        assertTrue(result.contains("Email:  joao@example.com"));
        assertTrue(result.contains("Goodbye!"));
    }

    @Test
    void shouldRejectBlankNameBeforeRequestingEmail() {
        StringWriter output = new StringWriter();
        AtomicInteger calls = new AtomicInteger();

        DeveloperRegistration registration = (name, email) -> {
            calls.incrementAndGet();
            throw new AssertionError("Unexpected registration");
        };

        createCli("3\n   \n0\n", output, registration).run();

        assertEquals(0, calls.get());
        assertTrue(output.toString().contains("Invalid developer name."));
        assertFalse(output.toString().contains("Developer email:"));
    }

    @Test
    void shouldRejectBlankEmailWithoutRegistration() {
        StringWriter output = new StringWriter();
        AtomicInteger calls = new AtomicInteger();

        DeveloperRegistration registration = (name, email) -> {
            calls.incrementAndGet();
            throw new AssertionError("Unexpected registration");
        };

        createCli("3\nYuri\n   \n0\n", output, registration).run();

        assertEquals(0, calls.get());
        assertTrue(output.toString().contains("Invalid developer email."));
    }

    @Test
    void shouldHandleRegistrationValidationFailure() {
        StringWriter output = new StringWriter();

        DeveloperRegistration registration = (name, email) -> {
            throw new IllegalArgumentException("Sensitive validation details");
        };

        createCli(
                "3\nYuri\nyuri@example.com\n0\n",
                output, registration).run();

        assertTrue(output.toString().contains("Invalid developer data."));
        assertFalse(output.toString().contains(
                "Sensitive validation details"));
    }

    @Test
    void shouldHidePersistenceFailureDetails() {
        StringWriter output = new StringWriter();

        DeveloperRegistration registration = (name, email) -> {
            throw new IllegalStateException("Sensitive database details");
        };

        createCli(
                "3\nYuri\nyuri@example.com\n0\n",
                output, registration).run();

        assertTrue(output.toString().contains(
                "Unable to register developer."));

        assertFalse(output.toString().contains(
                "Sensitive database details"));
    }

    @Test
    void shouldExitWhenInputEndsDuringNameEntry() {
        StringWriter output = new StringWriter();

        createCli("3\n", output, unusedRegistration()).run();

        assertTrue(output.toString().contains("Developer name:"));
        assertFalse(output.toString().contains("Goodbye!"));
    }

    @Test
    void shouldExitWhenInputEndsDuringEmailEntry() {
        StringWriter output = new StringWriter();

        createCli("3\nYuri\n", output, unusedRegistration()).run();

        assertTrue(output.toString().contains("Developer email:"));
        assertFalse(output.toString().contains("Goodbye!"));
    }

    private static DeveloperRegistration unusedRegistration() {
        return (name, email) -> {
            throw new AssertionError("Unexpected registration");
        };
    }

    private BootcampCli createCli(
            String input,
            StringWriter output,
            DeveloperRegistration registration) {

        DeveloperLookup lookup = new DeveloperLookup() {

            @Override
            public Optional<Developer> findById(long id) {
                throw new AssertionError("Unexpected ID lookup");
            }

            @Override
            public List<Developer> findByName(String name) {
                throw new AssertionError("Unexpected name lookup");
            }
        };

        return new BootcampCli(
                new StringReader(input),
                output,
                lookup,
                registration,
                bootcampService,
                new UnusedEnrollmentService());
    }
}
