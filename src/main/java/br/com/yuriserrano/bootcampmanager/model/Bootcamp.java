package br.com.yuriserrano.bootcampmanager.model;

import java.time.LocalDate;

/**
 * Represents a learning program with a defined date range.
 */
public class Bootcamp {

    private final long id;
    private final String name;
    private final String description;
    private final LocalDate startDate;
    private final LocalDate endDate;

    /**
     * Creates a bootcamp with the specified information and dates.
     *
     * @param id          the positive bootcamp identifier
     * @param name        the bootcamp name
     * @param description the bootcamp description
     * @param startDate   the bootcamp start date
     * @param endDate     the bootcamp end date
     * @throws IllegalArgumentException if the identifier is non-positive,
     *                                  the name or description is null or blank,
     *                                  either date is null,
     *                                  or the end date precedes the start date
     */
    public Bootcamp(long id, String name, String description,
            LocalDate startDate, LocalDate endDate) {
        if (id <= 0) {
            throw new IllegalArgumentException("Bootcamp ID must be positive");
        }

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bootcamp name cannot be blank");
        }

        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Bootcamp description cannot be blank");
        }

        if (startDate == null) {
            throw new IllegalArgumentException("Bootcamp start date cannot be null");
        }

        if (endDate == null) {
            throw new IllegalArgumentException("Bootcamp end date cannot be null");
        }

        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Bootcamp end date cannot be before start date");
        }

        this.id = id;
        this.name = name.strip();
        this.description = description.strip();
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }
}
