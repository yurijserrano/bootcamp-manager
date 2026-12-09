package br.com.yuriserrano.bootcampmanager.cli;

import java.io.PrintWriter;
import java.io.Reader;
import java.io.Writer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Scanner;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.ContentAlreadyCompletedException;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.service.EnrollmentService;

/**
 * Provides a simple interactive menu for Bootcamp Manager.
 */
public final class BootcampCli {

    private final Scanner input;
    private final PrintWriter output;
    private final DeveloperLookup developerLookup;
    private final DeveloperRegistration developerRegistration;
    private final BootcampService bootcampService;
    private final EnrollmentService enrollmentService;

    /**
     * Creates a CLI with externally supplied dependencies.
     *
     * @param input                 the input source
     * @param output                the output destination
     * @param developerLookup       the developer lookup service
     * @param developerRegistration the developer registration service
     * @param bootcampService       the bootcamp service
     * @param enrollmentService     the enrollment service
     * @throws NullPointerException if an argument is null
     */
    public BootcampCli(
            Reader input,
            Writer output,
            DeveloperLookup developerLookup,
            DeveloperRegistration developerRegistration,
            BootcampService bootcampService,
            EnrollmentService enrollmentService) {

        this.input = new Scanner(
                Objects.requireNonNull(input, "Input cannot be null"));

        this.output = new PrintWriter(
                Objects.requireNonNull(output, "Output cannot be null"),
                true);

        this.developerLookup = Objects.requireNonNull(
                developerLookup, "Developer lookup cannot be null");

        this.developerRegistration = Objects.requireNonNull(
                developerRegistration, "Developer registration cannot be null");

        this.bootcampService = Objects.requireNonNull(
                bootcampService, "Bootcamp service cannot be null");

        this.enrollmentService = Objects.requireNonNull(
                enrollmentService, "Enrollment service cannot be null");
    }

    /**
     * Runs the menu until the user exits or input ends.
     */
    public void run() {
        while (true) {
            output.println("=== Bootcamp Manager ===");
            output.println("1 - Find developer by ID");
            output.println("2 - Find developers by name");
            output.println("3 - Register developer");
            output.println("4 - Schedule bootcamp");
            output.println("5 - List bootcamps");
            output.println("6 - Find bootcamp by ID");
            output.println("7 - Add course to bootcamp");
            output.println("8 - Add mentorship to bootcamp");
            output.println("9 - Enroll developer in bootcamp");
            output.println("10 - Find enrollment by ID");
            output.println("11 - List enrollments");
            output.println("12 - Complete content");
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
                    if (!findDeveloperById()) {
                        return;
                    }
                }

                case "2" -> {
                    if (!findDevelopersByName()) {
                        return;
                    }
                }

                case "3" -> {
                    if (!registerDeveloper()) {
                        return;
                    }
                }

                case "4" -> {
                    if (!scheduleBootcamp()) {
                        return;
                    }
                }

                case "5" -> listBootcamps();

                case "6" -> {
                    if (!findBootcampById()) {
                        return;
                    }
                }

                case "7" -> {
                    if (!addCourse()) {
                        return;
                    }
                }

                case "8" -> {
                    if (!addMentorship()) {
                        return;
                    }
                }

                case "9" -> {
                    if (!enrollDeveloper()) {
                        return;
                    }
                }

                case "10" -> {
                    if (!findEnrollmentById()) {
                        return;
                    }
                }

                case "11" -> listEnrollments();

                case "12" -> {
                    if (!completeContent()) {
                        return;
                    }
                }

                default -> output.println("Invalid option.");
            }
        }
    }

    /**
     * Prompts for the enrollment and content to mark as completed.
     *
     * @return true to continue the CLI, or false if input ends
     */
    private boolean completeContent() {
        output.print("Enrollment ID: ");
        output.flush();
        if (!input.hasNextLine()) {
            return false;
        }

        long enrollmentId;
        try {
            enrollmentId = readPositiveId();
        } catch (NumberFormatException exception) {
            output.println("Invalid enrollment ID.");
            return true;
        }

        output.print("Content ID: ");
        output.flush();
        if (!input.hasNextLine()) {
            return false;
        }

        long contentId;
        try {
            contentId = readPositiveId();
        } catch (NumberFormatException exception) {
            output.println("Invalid content ID.");
            return true;
        }

        try {
            enrollmentService.completeContent(enrollmentId, contentId);
            output.println("Content completed successfully.");
        } catch (ContentAlreadyCompletedException exception) {
            output.println("Content is already completed.");
        } catch (IllegalArgumentException exception) {
            output.println("Enrollment not found or content not in its catalog.");
        } catch (IllegalStateException exception) {
            output.println("Unable to complete content.");
        }

        return true;
    }

    private long readPositiveId() {
        long id = Long.parseLong(input.nextLine().strip());
        if (id <= 0) {
            throw new NumberFormatException("ID must be positive");
        }
        return id;
    }

    /**
     * Lists enrollments in service order with their progress
     * and experience point summaries.
     */
    private void listEnrollments() {
        try {
            List<Enrollment> enrollments = enrollmentService.getEnrollments();

            if (enrollments.isEmpty()) {
                output.println("No enrollments found.");
                return;
            }

            output.println();
            output.println("Enrollments:");

            for (Enrollment enrollment : enrollments) {
                int completedCount = enrollment.getCompletedContents().size();

                int pendingCount = enrollment.getPendingContents().size();

                int totalCount = completedCount + pendingCount;

                output.println(enrollment.getId()
                        + " - " + enrollment.getDeveloper().getName()
                        + " | " + enrollment.getBootcamp().getName()
                        + " | Completed: " + completedCount
                        + "/" + totalCount
                        + " | XP: " + enrollment.getEarnedXp()
                        + "/" + enrollment.getBootcamp().getTotalAvailableXp());
            }

            output.println();
            output.println("Total enrollments: " + enrollments.size());

        } catch (IllegalStateException exception) {
            output.println("Unable to retrieve enrollments.");
        }
    }

    /**
     * Prompts for an enrollment ID and displays the matching
     * enrollment and its progress.
     *
     * @return true to continue the CLI, or false if input ends
     */
    private boolean findEnrollmentById() {
        output.print("Enrollment ID: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        long enrollmentId;

        try {
            enrollmentId = Long.parseLong(input.nextLine().strip());

        } catch (NumberFormatException exception) {
            output.println("Invalid enrollment ID.");
            return true;
        }

        if (enrollmentId <= 0) {
            output.println("Invalid enrollment ID.");
            return true;
        }

        try {
            Optional<Enrollment> result = enrollmentService.findById(enrollmentId);

            if (result.isEmpty()) {
                output.println("Enrollment not found.");
                return true;
            }

            output.println();
            output.println("Enrollment found.");

            printEnrollmentDetails(result.orElseThrow());

        } catch (IllegalStateException exception) {
            output.println("Unable to retrieve enrollment.");
        }

        return true;
    }

    /**
     * Performs an interactive developer enrollment in a bootcamp.
     *
     * @return false if the input stream has ended
     */
    private boolean enrollDeveloper() {
        output.print("Developer ID: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String rawDeveloperId = input.nextLine().trim();
        long developerId;

        try {
            developerId = Long.parseLong(rawDeveloperId);
        } catch (NumberFormatException exception) {
            output.println("Invalid developer ID.");
            return true;
        }

        if (developerId <= 0) {
            output.println("Invalid developer ID.");
            return true;
        }

        output.print("Bootcamp ID: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String rawBootcampId = input.nextLine().trim();
        long bootcampId;

        try {
            bootcampId = Long.parseLong(rawBootcampId);
        } catch (NumberFormatException exception) {
            output.println("Invalid bootcamp ID.");
            return true;
        }

        if (bootcampId <= 0) {
            output.println("Invalid bootcamp ID.");
            return true;
        }

        try {
            Enrollment enrollment = enrollmentService.enroll(
                    developerId, bootcampId);

            output.println("Enrollment created successfully.");
            output.println("Enrollment ID: " + enrollment.getId());
            output.println("Developer: " + enrollment.getDeveloper().getName());
            output.println("Bootcamp: " + enrollment.getBootcamp().getName());

        } catch (IllegalArgumentException exception) {
            output.println("Invalid enrollment request.");

        } catch (IllegalStateException exception) {
            output.println("Unable to create enrollment.");
        }

        return true;
    }

    /**
     * Performs an interactive developer lookup by ID.
     *
     * @return false if the input stream has ended
     */
    private boolean findDeveloperById() {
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

            output.println("Developer");
            printDeveloper(result.orElseThrow());

        } catch (IllegalStateException exception) {
            output.println("Unable to retrieve developer.");
        }

        return true;
    }

    /**
     * Performs an interactive developer lookup by name.
     *
     * @return false if the input stream has ended
     */
    private boolean findDevelopersByName() {
        output.print("Developer name: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String name = input.nextLine().strip();

        if (name.isBlank()) {
            output.println("Invalid developer name.");
            return true;
        }

        try {
            List<Developer> developers = developerLookup.findByName(name);

            if (developers.isEmpty()) {
                output.println("No developers found.");
                return true;
            }

            int count = developers.size();

            output.println(count + (count == 1
                    ? " developer found."
                    : " developers found."));

            for (int i = 0; i < count; i++) {
                output.println();
                output.println("Developer #" + (i + 1));
                printDeveloper(developers.get(i));
            }

        } catch (IllegalArgumentException exception) {
            output.println("Invalid developer name.");
        } catch (IllegalStateException exception) {
            output.println("Unable to retrieve developers.");
        }

        return true;
    }

    /**
     * Performs an interactive developer registration.
     *
     * @return false if the input stream has ended
     */
    private boolean registerDeveloper() {
        output.print("Developer name: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String name = input.nextLine().strip();

        if (name.isBlank()) {
            output.println("Invalid developer name.");
            return true;
        }

        output.print("Developer email: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String email = input.nextLine().strip();

        if (email.isBlank()) {
            output.println("Invalid developer email.");
            return true;
        }

        try {
            Developer developer = developerRegistration.register(
                    name, email);

            output.println();
            output.println("Developer registered successfully.");
            printDeveloper(developer);

        } catch (IllegalArgumentException exception) {
            output.println("Invalid developer data.");
        } catch (IllegalStateException exception) {
            output.println("Unable to register developer.");
        }

        return true;
    }

    /**
     * Performs interactive bootcamp scheduling.
     *
     * @return false if the input stream has ended
     */
    private boolean scheduleBootcamp() {
        output.print("Bootcamp name: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String name = input.nextLine().strip();

        if (name.isBlank()) {
            output.println("Invalid bootcamp name.");
            return true;
        }

        output.print("Bootcamp description: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String description = input.nextLine().strip();

        if (description.isBlank()) {
            output.println("Invalid bootcamp description.");
            return true;
        }

        output.print("Start date (yyyy-MM-dd): ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        LocalDate startDate;

        try {
            startDate = LocalDate.parse(input.nextLine().strip());
        } catch (DateTimeParseException exception) {
            output.println("Invalid start date.");
            return true;
        }

        output.print("End date (yyyy-MM-dd): ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        LocalDate endDate;

        try {
            endDate = LocalDate.parse(input.nextLine().strip());
        } catch (DateTimeParseException exception) {
            output.println("Invalid end date.");
            return true;
        }

        try {
            Bootcamp bootcamp = bootcampService.scheduleBootcamp(
                    name,
                    description,
                    startDate,
                    endDate);

            output.println();
            output.println("Bootcamp scheduled successfully.");
            printBootcamp(bootcamp);

        } catch (IllegalArgumentException exception) {
            output.println("Invalid bootcamp data.");
        } catch (IllegalStateException exception) {
            output.println("Unable to schedule bootcamp.");
        }

        return true;
    }

    /**
     * Lists all registered bootcamps in ascending ID order.
     */
    private void listBootcamps() {
        try {
            List<Bootcamp> bootcamps = bootcampService.getBootcamps();

            if (bootcamps.isEmpty()) {
                output.println("No bootcamps found.");
                return;
            }

            int count = bootcamps.size();

            output.println(count + (count == 1
                    ? " bootcamp found."
                    : " bootcamps found."));

            for (int i = 0; i < count; i++) {
                output.println();
                output.println("Bootcamp #" + (i + 1));
                printBootcamp(bootcamps.get(i));
            }

        } catch (IllegalStateException exception) {
            output.println("Unable to retrieve bootcamps.");
        }
    }

    /**
     * Prompts for a bootcamp ID and displays the matching bootcamp
     * and its content catalog.
     *
     * @return true to continue the CLI, or false if input ends
     */
    private boolean findBootcampById() {
        output.print("Bootcamp ID: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        long id;

        try {
            id = Long.parseLong(input.nextLine().strip());
        } catch (NumberFormatException exception) {
            output.println("Invalid bootcamp ID.");
            return true;
        }

        if (id <= 0) {
            output.println("Invalid bootcamp ID.");
            return true;
        }

        try {
            Optional<Bootcamp> result = bootcampService.findById(id);

            if (result.isEmpty()) {
                output.println("Bootcamp not found.");
                return true;
            }

            Bootcamp bootcamp = result.orElseThrow();

            output.println();
            output.println("Bootcamp found.");

            printBootcamp(bootcamp);
            printContentCatalog(bootcamp);

        } catch (IllegalStateException exception) {
            output.println("Unable to retrieve bootcamp.");
        }

        return true;
    }

    /**
     * Prompts for course details and adds the course to an existing bootcamp.
     *
     * @return true to continue the CLI, or false if input ends
     */
    private boolean addCourse() {
        output.print("Bootcamp ID: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        long bootcampId;

        try {
            bootcampId = Long.parseLong(input.nextLine().strip());
        } catch (NumberFormatException exception) {
            output.println("Invalid bootcamp ID.");
            return true;
        }

        if (bootcampId <= 0) {
            output.println("Invalid bootcamp ID.");
            return true;
        }

        try {
            Optional<Bootcamp> result = bootcampService.findById(bootcampId);

            if (result.isEmpty()) {
                output.println("Bootcamp not found.");
                return true;
            }

            Bootcamp bootcamp = result.orElseThrow();

            if (bootcamp.isContentsLocked()) {
                output.println("Bootcamp catalog is locked.");
                return true;
            }

        } catch (IllegalStateException exception) {
            output.println("Unable to add course to bootcamp.");
            return true;
        }

        output.print("Course title: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String title = input.nextLine().strip();

        if (title.isBlank()) {
            output.println("Invalid course title.");
            return true;
        }

        output.print("Course description: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String description = input.nextLine().strip();

        if (description.isBlank()) {
            output.println("Invalid course description.");
            return true;
        }

        output.print("Duration in hours: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        int durationHours;

        try {
            durationHours = Integer.parseInt(input.nextLine().strip());
        } catch (NumberFormatException exception) {
            output.println("Invalid course duration.");
            return true;
        }

        try {
            Course.validateDurationHours(durationHours);
        } catch (IllegalArgumentException exception) {
            output.println(exception.getMessage());
            return true;
        }

        try {
            Course course = bootcampService.addCourse(
                    bootcampId,
                    title,
                    description,
                    durationHours);

            output.println();
            output.println("Course added successfully.");

            printCourse(course);

        } catch (IllegalArgumentException exception) {
            output.println("Invalid bootcamp ID or course data.");

        } catch (IllegalStateException exception) {
            output.println("Unable to add course to bootcamp.");
        }

        return true;
    }

    /**
     * Prompts for mentorship details and adds the mentorship
     * to an existing bootcamp.
     *
     * @return true to continue the CLI, or false if input ends
     */
    private boolean addMentorship() {
        output.print("Bootcamp ID: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        long bootcampId;

        try {
            bootcampId = Long.parseLong(input.nextLine().strip());
        } catch (NumberFormatException exception) {
            output.println("Invalid bootcamp ID.");
            return true;
        }

        if (bootcampId <= 0) {
            output.println("Invalid bootcamp ID.");
            return true;
        }

        Bootcamp bootcamp;

        try {
            Optional<Bootcamp> result = bootcampService.findById(bootcampId);

            if (result.isEmpty()) {
                output.println("Bootcamp not found.");
                return true;
            }

            bootcamp = result.orElseThrow();

            if (bootcamp.isContentsLocked()) {
                output.println("Bootcamp catalog is locked.");
                return true;
            }

        } catch (IllegalStateException exception) {
            output.println("Unable to add mentorship to bootcamp.");
            return true;
        }

        output.print("Mentorship title: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String title = input.nextLine().strip();

        if (title.isBlank()) {
            output.println("Invalid mentorship title.");
            return true;
        }

        output.print("Mentorship description: ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        String description = input.nextLine().strip();

        if (description.isBlank()) {
            output.println("Invalid mentorship description.");
            return true;
        }

        output.print("Mentorship date (yyyy-MM-dd): ");
        output.flush();

        if (!input.hasNextLine()) {
            return false;
        }

        LocalDate date;

        try {
            date = LocalDate.parse(input.nextLine().strip());
        } catch (DateTimeParseException exception) {
            output.println("Invalid mentorship date.");
            return true;
        }

        try {
            bootcamp.validateMentorshipDate(date);
        } catch (IllegalArgumentException exception) {
            output.println(exception.getMessage());
            return true;
        }

        try {
            Mentorship mentorship = bootcampService.addMentorship(
                    bootcampId,
                    title,
                    description,
                    date);

            output.println();
            output.println("Mentorship added successfully.");
            printMentorship(mentorship);

        } catch (IllegalArgumentException exception) {
            output.println("Invalid bootcamp ID or mentorship data.");

        } catch (IllegalStateException exception) {
            output.println("Unable to add mentorship to bootcamp.");
        }

        return true;
    }

    /**
     * Displays an enrollment, its progress and experience points.
     *
     * @param enrollment the enrollment to display
     */
    private void printEnrollmentDetails(Enrollment enrollment) {
        List<Content> completedContents = enrollment.getCompletedContents();

        List<Content> pendingContents = enrollment.getPendingContents();

        output.println("Enrollment ID: " + enrollment.getId());
        output.println("Developer: " + enrollment.getDeveloper().getName());
        output.println("Bootcamp: " + enrollment.getBootcamp().getName());

        output.println("Completed contents: " + completedContents.size());
        output.println("Pending contents: " + pendingContents.size());
        output.println("Earned XP: " + enrollment.getEarnedXp());
        output.println("Total available XP: "
                + enrollment.getBootcamp().getTotalAvailableXp());

        output.println();

        printEnrollmentContents(
                "Completed contents:", completedContents);

        output.println();

        printEnrollmentContents(
                "Pending contents:", pendingContents);
    }

    /**
     * Displays an ordered group of enrollment contents.
     *
     * @param heading  the heading of the content group
     * @param contents the contents to display
     */
    private void printEnrollmentContents(
            String heading, List<Content> contents) {

        output.println(heading);

        if (contents.isEmpty()) {
            output.println("  None.");
            return;
        }

        for (Content content : contents) {
            output.println("  " + content.getId()
                    + " - " + content.getTitle()
                    + " (" + content.calculateXp() + " XP)");
        }
    }

    /**
     * Prints a developer using the shared CLI format.
     *
     * @param developer the developer to display
     */
    private void printDeveloper(Developer developer) {
        output.println("  ID:     " + developer.getId());
        output.println("  Name:   " + developer.getName());
        output.println("  Email:  " + developer.getEmail());
    }

    /**
     * Prints a bootcamp using the shared CLI format.
     *
     * @param bootcamp the bootcamp to display
     */
    private void printBootcamp(Bootcamp bootcamp) {
        output.println("  ID:          " + bootcamp.getId());
        output.println("  Name:        " + bootcamp.getName());
        output.println("  Description: " + bootcamp.getDescription());
        output.println("  Start date:  " + bootcamp.getStartDate());
        output.println("  End date:    " + bootcamp.getEndDate());
    }

    /**
     * Displays the catalog status, summary and ordered contents
     * of a bootcamp.
     *
     * @param bootcamp the bootcamp whose catalog is displayed
     */
    private void printContentCatalog(Bootcamp bootcamp) {
        List<Content> contents = bootcamp.getContents();

        long courses = contents.stream()
                .filter(Course.class::isInstance)
                .count();

        long mentorships = contents.stream()
                .filter(Mentorship.class::isInstance)
                .count();

        output.println();
        output.println("=== Content Catalog ===");
        output.println("  Status:       "
                + (bootcamp.isContentsLocked() ? "Locked" : "Unlocked"));
        output.println("  Contents:     " + contents.size());
        output.println("  Courses:      " + courses);
        output.println("  Mentorships:  " + mentorships);
        output.println("  Available XP: " + bootcamp.getTotalAvailableXp());

        if (contents.isEmpty()) {
            output.println();
            output.println("No contents found.");
            return;
        }

        for (int i = 0; i < contents.size(); i++) {
            Content content = contents.get(i);

            output.println();

            if (content instanceof Course course) {
                output.println("Content #" + (i + 1) + " - Course");
                printCourse(course);

            } else if (content instanceof Mentorship mentorship) {
                output.println("Content #" + (i + 1) + " - Mentorship");
                printMentorship(mentorship);

            } else {
                output.println("Content #" + (i + 1) + " - Content");
                output.println("  ID:          " + content.getId());
                output.println("  Title:       " + content.getTitle());
                output.println("  Description: " + content.getDescription());
                output.println("  XP:          " + content.calculateXp());
            }
        }
    }

    /**
     * Displays the details and experience points of a course.
     *
     * @param course the course to display
     */
    private void printCourse(Course course) {
        output.println("  ID:          " + course.getId());
        output.println("  Title:       " + course.getTitle());
        output.println("  Description: " + course.getDescription());
        output.println("  Duration:    " + course.getDurationHours() + " hours");
        output.println("  XP:          " + course.calculateXp());
    }

    /**
     * Displays the details and experience points of a mentorship.
     *
     * @param mentorship the mentorship to display
     */
    private void printMentorship(Mentorship mentorship) {
        output.println("  ID:          " + mentorship.getId());
        output.println("  Title:       " + mentorship.getTitle());
        output.println("  Description: " + mentorship.getDescription());
        output.println("  Date:        " + mentorship.getDate());
        output.println("  XP:          " + mentorship.calculateXp());
    }
}
