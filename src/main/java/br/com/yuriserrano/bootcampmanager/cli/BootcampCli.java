package br.com.yuriserrano.bootcampmanager.cli;

import java.io.PrintWriter;
import java.io.Reader;
import java.io.Writer;
import java.util.Objects;
import java.util.Scanner;

/**
 * Provides a simple interactive menu for Bootcamp Manager.
 */
public final class BootcampCli {

    private final Scanner input;
    private final PrintWriter output;

    /**
     * Creates a CLI with externally supplied input and output.
     *
     * @param input  the input source
     * @param output the output destination
     * @throws NullPointerException if an argument is null
     */
    public BootcampCli(Reader input, Writer output) {
        this.input = new Scanner(
                Objects.requireNonNull(input, "Input cannot be null"));

        this.output = new PrintWriter(
                Objects.requireNonNull(output, "Output cannot be null"),
                true);
    }

    /**
     * Runs the menu until the user exits or input ends.
     */
    public void run() {
        while (true) {
            output.println("=== Bootcamp Manager ===");
            output.println("0 - Exit");
            output.print("Choose an option: ");
            output.flush();

            if (!input.hasNextLine()) {
                return;
            }

            String option = input.nextLine().trim();

            if ("0".equals(option)) {
                output.println("Goodbye!");
                return;
            }

            output.println("Invalid option.");
        }
    }
}
