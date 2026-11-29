package br.com.yuriserrano.bootcampmanager.cli;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;

import org.junit.jupiter.api.Test;

class BootcampCliTest {

    @Test
    void shouldExitWhenZeroIsSelected() {
        StringWriter output = new StringWriter();

        BootcampCli cli = new BootcampCli(
                new StringReader("0\n"), output);

        cli.run();

        assertTrue(output.toString().contains("Goodbye!"));
        assertFalse(output.toString().contains("Invalid option."));
    }

    @Test
    void shouldRejectInvalidOptionAndContinue() {
        StringWriter output = new StringWriter();

        BootcampCli cli = new BootcampCli(
                new StringReader("99\n0\n"), output);

        cli.run();

        assertTrue(output.toString().contains("Invalid option."));
        assertTrue(output.toString().contains("Goodbye!"));
    }

    @Test
    void shouldExitGracefullyWhenInputEnds() {
        StringWriter output = new StringWriter();

        BootcampCli cli = new BootcampCli(
                new StringReader(""), output);

        cli.run();

        assertTrue(output.toString().contains("Choose an option:"));
        assertFalse(output.toString().contains("Goodbye!"));
    }
}
