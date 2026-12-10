package br.com.yuriserrano.bootcampmanager.model;

/**
 * Represents a developer who can participate in bootcamps.
 */
public class Developer {

    private final long id;
    private final String name;
    private final String email;

    /**
     * Creates a developer with the specified identity information.
     *
     * @param id the positive developer identifier
     * @param name the developer name
     * @param email the developer email address
     * @throws IllegalArgumentException if the identifier is non-positive
     *         or the name or email is null or blank
     */
    public Developer(long id, String name, String email) {
        if (id <= 0) {
            throw new IllegalArgumentException(
                "Developer ID must be positive"
            );
        }

        validateDetails(name, email);
        this.id = id;
        this.name = name.strip();
        this.email = email.strip();
    }

    /**
     * Validates identity information before an identifier is assigned.
     *
     * @param name the developer name
     * @param email the developer email address
     * @throws IllegalArgumentException if either argument is null or blank
     */
    public static void validateDetails(String name, String email) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                "Developer name cannot be blank"
            );
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                "Developer email cannot be blank"
            );
        }
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }
}
