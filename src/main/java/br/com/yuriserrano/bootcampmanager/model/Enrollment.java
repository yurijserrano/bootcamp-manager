package br.com.yuriserrano.bootcampmanager.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Represents a {@link Developer} enrolled in a {@link Bootcamp}.
 */
public class Enrollment {

    private final long id;
    private final Developer developer;
    private final Bootcamp bootcamp;
    private final Set<Long> completedContentIds = new HashSet<>();

    /**
     * Creates an enrollment for a developer in a bootcamp.
     *
     * @param id        the positive enrollment identifier
     * @param developer the enrolled developer
     * @param bootcamp  the bootcamp being attended
     * @throws IllegalArgumentException if the identifier is non-positive,
     *                                  either reference is null, or the bootcamp
     *                                  has no contents
     */
    public Enrollment(long id, Developer developer, Bootcamp bootcamp) {
        if (id <= 0) {
            throw new IllegalArgumentException(
                    "Enrollment ID must be positive");
        }

        if (developer == null) {
            throw new IllegalArgumentException(
                    "Enrollment developer cannot be null");
        }

        if (bootcamp == null) {
            throw new IllegalArgumentException(
                    "Enrollment bootcamp cannot be null");
        }

        if (bootcamp.getContents().isEmpty()) {
            throw new IllegalArgumentException(
                    "Cannot enroll in a bootcamp without content");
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

    /**
     * Marks a bootcamp content item as completed.
     *
     * @param contentId the identifier of the content to complete
     * @throws IllegalArgumentException if the content does not belong
     *                                  to this bootcamp
     * @throws IllegalStateException    if the content is already completed
     */
    public void completeContent(long contentId) {
        boolean found = false;

        for (Content content : bootcamp.getContents()) {
            if (content.getId() == contentId) {
                found = true;
                break;
            }
        }

        if (!found) {
            throw new IllegalArgumentException(
                    "Content does not belong to this bootcamp");
        }

        if (!completedContentIds.add(contentId)) {
            throw new IllegalStateException(
                    "Content is already completed");
        }
    }

    /**
     * Returns an unmodifiable snapshot of completed contents
     * in bootcamp insertion order.
     *
     * @return the completed contents
     */
    public List<Content> getCompletedContents() {
        List<Content> completed = new ArrayList<>();

        for (Content content : bootcamp.getContents()) {
            if (completedContentIds.contains(content.getId())) {
                completed.add(content);
            }
        }

        return List.copyOf(completed);
    }

    /**
     * Returns an unmodifiable snapshot of pending contents
     * in bootcamp insertion order.
     *
     * @return the pending contents
     */
    public List<Content> getPendingContents() {
        List<Content> pending = new ArrayList<>();

        for (Content content : bootcamp.getContents()) {
            if (!completedContentIds.contains(content.getId())) {
                pending.add(content);
            }
        }

        return List.copyOf(pending);
    }

    /**
     * Calculates the total experience points earned from completed contents.
     *
     * @return the accumulated experience points
     */
    public long getEarnedXp() {
        long totalXp = 0L;

        for (Content content : getCompletedContents()) {
            totalXp += content.calculateXp();
        }

        return totalXp;
    }
}
