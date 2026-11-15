package br.com.yuriserrano.bootcampmanager.model;

/**
 * Represents a {@link Developer} enrolled in a {@link Bootcamp}.
 */
public class Enrollment {

    private final long id;
    private final Developer developer;
    private final Bootcamp bootcamp;


    /**
     * Creates an enrollment for a developer in a bootcamp.
     *
     * @param id the positive enrollment identifier
     * @param developer the enrolled developer
     * @param bootcamp the bootcamp being attended
     * @throws IllegalArgumentException if the identifier is non-positive,
     *         either reference is null, or the bootcamp has no contents
     */
    public Enrollment(long id, Developer developer, Bootcamp bootcamp) {
        if (id <= 0) {
            throw new IllegalArgumentException(
                "Enrollment ID must be positive"
            );
        }

        if (developer == null) {
            throw new IllegalArgumentException(
                "Enrollment developer cannot be null"
            );
        }

        if (bootcamp == null) {
            throw new IllegalArgumentException(
                "Enrollment bootcamp cannot be null"
            );
        }

        if (bootcamp.getContents().isEmpty()) {
            throw new IllegalArgumentException(
                "Cannot enroll in a bootcamp without content"
            );
        }

        this.id = id;
        this.developer = developer;
        this.bootcamp = bootcamp;
    }


    public long getId() {
        return id;
    }


    public Developer getDeveloper() {
        return developer;
    }


    public Bootcamp getBootcamp() {
        return bootcamp;
    }
}
