package br.com.yuriserrano.bootcampmanager.repository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;

/**
 * Stores bootcamps in memory and lists them in ascending ID order.
 */
public final class InMemoryBootcampRepository
                implements BootcampRepository {

        private final Map<Long, Bootcamp> bootcamps = new LinkedHashMap<>();
        private long highestAssignedId;

        /**
         * Stores a bootcamp unless its identifier already exists.
         *
         * @param bootcamp the bootcamp to store
         * @throws NullPointerException     if bootcamp is null
         * @throws IllegalArgumentException if the ID is already registered
         */
        @Override
        public void insert(Bootcamp bootcamp) {
                Objects.requireNonNull(bootcamp, "Bootcamp cannot be null");

                if (bootcamps.putIfAbsent(
                                bootcamp.getId(), bootcamp) != null) {

                        throw new IllegalArgumentException(
                                        "Bootcamp ID is already registered");
                }

                highestAssignedId = Math.max(
                                highestAssignedId, bootcamp.getId());
        }

        /**
         * Finds a stored bootcamp by its identifier.
         *
         * @param id the bootcamp identifier
         * @return the bootcamp, or an empty Optional if not found
         */
        @Override
        public Optional<Bootcamp> findById(long id) {
                return Optional.ofNullable(bootcamps.get(id));
        }

        /**
         * Returns an unmodifiable snapshot ordered by ascending ID.
         *
         * @return the stored bootcamps ordered by ID
         */
        @Override
        public List<Bootcamp> findAll() {
                return bootcamps.values()
                                .stream()
                                .sorted(Comparator.comparingLong(Bootcamp::getId))
                                .toList();
        }

        /**
         * Creates a bootcamp with the next available positive ID.
         *
         * @param name        the bootcamp name
         * @param description the bootcamp description
         * @param startDate   the start date
         * @param endDate     the end date
         * @return the newly registered bootcamp
         * @throws IllegalArgumentException if the details are invalid
         * @throws IllegalStateException    if no larger positive ID is available
         */
        @Override
        public Bootcamp create(
                        String name,
                        String description,
                        LocalDate startDate,
                        LocalDate endDate) {

                Bootcamp.validateDetails(
                                name, description, startDate, endDate);

                if (highestAssignedId == Long.MAX_VALUE) {
                        throw new IllegalStateException(
                                        "Cannot generate another bootcamp ID");
                }

                Bootcamp bootcamp = new Bootcamp(
                                highestAssignedId + 1,
                                name,
                                description,
                                startDate,
                                endDate);

                insert(bootcamp);

                return bootcamp;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Course addCourse(
                        long bootcampId,
                        String title,
                        String description,
                        int durationHours) {

                if (bootcampId <= 0) {
                        throw new IllegalArgumentException(
                                        "Bootcamp ID must be positive");
                }

                Bootcamp bootcamp = findById(bootcampId)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "Bootcamp not found: " + bootcampId));

                long lastId = bootcamp.getContents()
                                .stream()
                                .mapToLong(Content::getId)
                                .max()
                                .orElse(0L);

                if (lastId == Long.MAX_VALUE) {
                        throw new IllegalStateException(
                                        "Cannot generate another content ID");
                }

                Course course = new Course(
                                lastId + 1,
                                title,
                                description,
                                durationHours);

                bootcamp.addContent(course);

                return course;
        }
}
