package br.com.yuriserrano.bootcampmanager.model;

public abstract class Content {

    private final long id;
    private final String title;
    private final String description;

    protected Content(long id, String title, String description) {
        if (id <= 0) {
            throw new IllegalArgumentException("Content ID must be positive");
        }

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Content title cannot be blank");
        }

        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Content description cannot be blank");
        }

        this.id = id;
        this.title = title.strip();
        this.description = description.strip();
    }

    public long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    /**
     * Calculates the experience points awarded for completing this content.
     *
     * @return the experience points awarded
     */
    public abstract int calculateXp();
}
