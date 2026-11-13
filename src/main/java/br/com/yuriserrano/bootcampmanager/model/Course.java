package br.com.yuriserrano.bootcampmanager.model;

/**
 * Represents a {@link Content} activity that awards experience points
 * based on its duration in hours.
 */
public class Course extends Content {

    private static final int XP_PER_HOUR = 10;

    private final int durationHours;

    /**
     * Creates a course with the specified content information and duration.
     *
     * @param id            the positive content identifier
     * @param title         the course title
     * @param description   the course description
     * @param durationHours the course duration in hours
     * @throws IllegalArgumentException if any argument is invalid
     */

    public Course(long id, String title, String description, int durationHours) {
        super(id, title, description);

        if (durationHours <= 0) {
            throw new IllegalArgumentException("Course duration must be positive");
        }

        this.durationHours = durationHours;
    }

    public int getDurationHours() {
        return durationHours;
    }

    /**
     * {@inheritDoc}
     *
     * <p> Each course hour awards {@value #XP_PER_HOUR} XP.</p>
     */
    @Override
    public int calculateXp() {
        return durationHours * XP_PER_HOUR;
    }
}
