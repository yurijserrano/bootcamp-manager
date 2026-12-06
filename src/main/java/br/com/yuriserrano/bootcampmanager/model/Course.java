package br.com.yuriserrano.bootcampmanager.model;

/**
 * Represents a {@link Content} activity that awards experience points
 * based on its duration in hours.
 */
public class Course extends Content {

    private static final int XP_PER_HOUR = 10;

    private static final int MAX_DURATION_HOURS = Integer.MAX_VALUE / XP_PER_HOUR;

    private final int durationHours;

    /**
     * Creates a course with the specified content information and duration.
     *
     * @param id            the positive content identifier
     * @param title         the course title
     * @param description   the course description
     * @param durationHours the course duration in hours
     * @throws IllegalArgumentException if any argument is invalid or the
     *                                  duration would cause XP overflow
     */
    public Course(long id, String title, String description, int durationHours) {
        super(id, title, description);

        validateDurationHours(durationHours);

        this.durationHours = durationHours;
    }

    /**
     * Validates whether a course duration is positive and can
     * be used to calculate XP without integer overflow.
     *
     * @param durationHours the course duration in hours
     * @throws IllegalArgumentException if the duration is invalid
     */
    public static void validateDurationHours(int durationHours) {
        if (durationHours <= 0) {
            throw new IllegalArgumentException(
                    "Course duration must be positive");
        }

        if (durationHours > MAX_DURATION_HOURS) {
            throw new IllegalArgumentException(
                    "Course duration exceeds the maximum supported hours");
        }
    }

    public int getDurationHours() {
        return durationHours;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Each course hour awards {@value #XP_PER_HOUR} XP.
     * </p>
     */
    @Override
    public int calculateXp() {
        return durationHours * XP_PER_HOUR;
    }
}
