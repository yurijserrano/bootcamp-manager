package br.com.yuriserrano.bootcampmanager.model;

import java.time.LocalDate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents a learning program with a defined date range.
 */
public class Bootcamp {

    private final long id;
    private final String name;
    private final String description;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final Map<Long, Content> contents = new LinkedHashMap<>();
    private boolean contentsLocked;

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
            throw new IllegalArgumentException(
                    "Bootcamp ID must be positive");
        }

        validateDetails(name, description, startDate, endDate);

        this.id = id;
        this.name = name.strip();
        this.description = description.strip();
        this.startDate = startDate;
        this.endDate = endDate;
    }

    /**
     * Validates bootcamp details independently of its identifier.
     *
     * @param name        the bootcamp name
     * @param description the bootcamp description
     * @param startDate   the bootcamp start date
     * @param endDate     the bootcamp end date
     * @throws IllegalArgumentException if the name or description is
     *                                  null or blank, either date is null,
     *                                  or the end date precedes the start date
     */
    public static void validateDetails(
            String name,
            String description,
            LocalDate startDate,
            LocalDate endDate) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Bootcamp name cannot be blank");
        }

        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException(
                    "Bootcamp description cannot be blank");
        }

        if (startDate == null) {
            throw new IllegalArgumentException(
                    "Bootcamp start date cannot be null");
        }

        if (endDate == null) {
            throw new IllegalArgumentException(
                    "Bootcamp end date cannot be null");
        }

        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException(
                    "Bootcamp end date cannot be before start date");
        }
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

    /**
     * Adds a {@link Content} item to this bootcamp.
     *
     * @param content the content to add
     * @throws IllegalArgumentException if content is null, its ID
     *                                  is already registered in this bootcamp,
     *                                  or its mentorship date is outside
     *                                  the bootcamp period
     * @throws IllegalStateException    if the content catalog is locked
     */
    public void addContent(Content content) {
        if (contentsLocked) {
            throw new IllegalStateException(
                    "Cannot add content after enrollment has started");
        }

        if (content == null) {
            throw new IllegalArgumentException("Content cannot be null");
        }

        if (content instanceof Mentorship mentorship) {
            validateMentorshipDate(mentorship.getDate());
        }

        if (contents.putIfAbsent(content.getId(), content) != null) {
            throw new IllegalArgumentException("Content ID is already registered in this bootcamp");
        }
    }

    /**
     * Validates whether a mentorship date falls within this bootcamp's
     * inclusive date range.
     *
     * @param date the mentorship date
     * @throws IllegalArgumentException if the date is null or outside
     *                                  the bootcamp period
     */
    public void validateMentorshipDate(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException(
                    "Mentorship date cannot be null");
        }

        if (date.isBefore(startDate) || date.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Mentorship date must be within the bootcamp period");
        }
    }

    /**
     * Returns an unmodifiable snapshot of this bootcamp's contents
     * in insertion order.
     *
     * @return the ordered list of contents
     */
    public List<Content> getContents() {
        return List.copyOf(contents.values());
    }

    /**
     * Returns the total experience points available in this bootcamp's
     * content catalog.
     *
     * @return the total available experience points
     */
    public long getTotalAvailableXp() {
        return contents.values().stream()
                .mapToLong(Content::calculateXp)
                .sum();
    }

    /**
     * Permanently locks the content catalog against further additions.
     * Subsequent calls have no additional effect.
     */
    public void lockContents() {
        contentsLocked = true;
    }

    /**
     * Indicates whether the content catalog is locked.
     *
     * @return true if the catalog is locked, false otherwise
     */
    public boolean isContentsLocked() {
        return contentsLocked;
    }
}
