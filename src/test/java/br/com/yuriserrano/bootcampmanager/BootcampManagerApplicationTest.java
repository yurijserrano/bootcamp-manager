package br.com.yuriserrano.bootcampmanager;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;

import org.junit.jupiter.api.Test;

class BootcampManagerApplicationTest {

    @Test
    void shouldStartCliAndExitUsingInjectedStreams() {
        StringWriter output = new StringWriter();

        BootcampManagerApplication.run(
                new StringReader("0\n"),
                output);

        String result = output.toString();

        assertTrue(result.contains("=== Bootcamp Manager ==="));
        assertTrue(result.contains("0 - Exit"));
        assertTrue(result.contains("Goodbye!"));
    }
}
