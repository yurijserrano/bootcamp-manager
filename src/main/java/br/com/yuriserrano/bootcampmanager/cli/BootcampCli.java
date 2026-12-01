package br.com.yuriserrano.bootcampmanager.cli;

import java.io.PrintWriter;
import java.io.Reader;
import java.io.Writer;
import java.util.Objects;
import java.util.Optional;
import java.util.Scanner;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;

/**
 * Provides a simple interactive menu for Bootcamp Manager.
 */
public final class BootcampCli {

    private final Scanner input;
    private final PrintWriter output;
    private final DeveloperLookup developerLookup;

    /**
     * Creates a CLI with externally supplied dependencies.
     *
     * @param input           the input source
     * @param output          the output destination
     * @param developerLookup the developer lookup service
     * @throws NullPointerException if an argument is null
     */
    public BootcampCli(
            Reader input,
            Writer output,
            DeveloperLookup developerLookup) {

        this.input = new Scanner(
                Objects.requireNonNull(input, "Input cannot be null"));

        this.output = new PrintWriter(
                Objects.requireNonNull(output, "Output cannot be null"),
                true);

        this.developerLookup = Objects.requireNonNull(
                developerLookup, "Developer lookup cannot be null");
    }

    /**
     * Runs the menu until the user exits or input ends.
     */
    public void run() {
        while (true) {
            output.println("=== Bootcamp Manager ===");
            output.println("1 - Find developer by ID");
            output.println("0 - Exit");
            output.print("Choose an option: ");
            output.flush();

            if (!input.hasNextLine()) {
                return;
            }

            String option = input.nextLine().trim();

            switch (option) {
                case "0" -> {
                    output.println("Goodbye!");
                    return;
                }
                case "1" -> {
                    if (!findDeveloper()) {
                        return;
                    }
                }
                default -> output.println("Invalid option.");
            }
        }
    }

    /**
     * Performs an interactive developer lookup.
     *
     * @return false if the input stream has ended
     */
    private boolean findDeveloper() {
        output.print("Developer ID: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String rawId = input.nextLine().trim();
        long id;

        try {
            id = Long.parseLong(rawId);
        } catch (NumberFormatException exception) {
            output.println("Invalid developer ID.");
            return true;
        }

        if (id <= 0) {
            output.println("Invalid developer ID.");
            return true;
        }

        try {
            Optional<Developer> result = developerLookup.findById(id);

            if (result.isEmpty()) {
                output.println("Developer not found.");
                return true;
            }

            Developer developer = result.orElseThrow();

            output.println("ID: " + developer.getId());
            output.println("Name: " + developer.getName());
            output.println("Email: " + developer.getEmail());

        } catch (IllegalStateException exception) {
            output.println("Unable to retrieve developer.");
        }

        return true;
    }
}
