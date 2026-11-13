package br.com.yuriserrano.bootcampmanager.model;

import java.time.LocalDate;

/**
 * Represents a scheduled {@link Content} activity that awards
 * a fixed amount of experience points.
 */
public class Mentorship extends Content {

    private static final int MENTORSHIP_XP = 30;

    private final LocalDate date;

    /**
     * Creates a mentorship with the specified content details and date.
     *
     * @param id          the positive content identifier
     * @param title       the mentorship title
     * @param description the mentorship description
     * @param date        the mentorship date
     * @throws IllegalArgumentException if any argument is invalid
     */
    public Mentorship(long id, String title, String description, LocalDate date) {
        super(id, title, description);

        if (date == null) {
            throw new IllegalArgumentException("Mentorship date cannot be null");
        }

        this.date = date;
    }

    /**
     * Returns the scheduled date of this mentorship.
     *
     * @return the mentorship date
     */
    public LocalDate getDate() {
        return date;
    }

    /**
     * {@inheritDoc}
     *
     * <p> Each mentorship awards {@value #MENTORSHIP_XP} XP.</p>
     */
    @Override
    public int calculateXp() {
        return MENTORSHIP_XP;
    }
}