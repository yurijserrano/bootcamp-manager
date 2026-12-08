package br.com.yuriserrano.bootcampmanager.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;

/**
 * Defines storage operations for bootcamps.
 */
public interface BootcampRepository {

        /**
         * Stores a bootcamp with its existing identifier.
         *
         * @param bootcamp the bootcamp to store
         * @throws NullPointerException     if bootcamp is null
         * @throws IllegalArgumentException if the ID is already registered
         *                                  or a content type is unsupported
         *                                  by the storage implementation
         * @throws IllegalStateException    if persistence fails
         */
        void insert(Bootcamp bootcamp);

        /**
         * Finds a bootcamp by its identifier.
         *
         * <p>
         * Object identity is not guaranteed across retrievals.
         * </p>
         *
         * @param id the bootcamp identifier
         * @return the bootcamp, or an empty Optional if not found
         * @throws IllegalStateException if retrieval fails or stored data
         *                               is incompatible with the domain
         */
        Optional<Bootcamp> findById(long id);

        /**
         * Returns an unmodifiable list of stored bootcamps
         * ordered by ascending ID.
         *
         * <p>
         * The returned list does not guarantee immutable bootcamp objects
         * or a single transactional snapshot.
         * </p>
         *
         * @return the registered bootcamps ordered by ID
         * @throws IllegalStateException if retrieval fails or stored data
         *                               is incompatible with the domain
         */
        List<Bootcamp> findAll();

        /**
         * Creates and stores a bootcamp with an automatically assigned ID.
         *
         * <p>
         * The assigned identifier is positive and unique within the repository.
         * Identifiers are not guaranteed to be consecutive or increasing.
         * </p>
         *
         * @param name        the bootcamp name
         * @param description the bootcamp description
         * @param startDate   the start date
         * @param endDate     the end date
         * @return the stored bootcamp with its assigned ID
         * @throws IllegalArgumentException if the bootcamp details are invalid
         * @throws IllegalStateException    if an identifier cannot be assigned
         *                                  or persistence fails
         */
        Bootcamp create(
                        String name,
                        String description,
                        LocalDate startDate,
                        LocalDate endDate);

        /**
         * Adds a course to an existing bootcamp catalog.
         *
         * <p>
         * The content identifier is generated within the bootcamp,
         * and the course is appended to the end of the catalog.
         * </p>
         *
         * @param bootcampId    the positive bootcamp identifier
         * @param title         the course title
         * @param description   the course description
         * @param durationHours the course duration in hours
         * @return the stored course with its assigned ID
         * @throws IllegalArgumentException if the bootcamp does not exist
         *                                  or the supplied arguments are invalid
         * @throws IllegalStateException    if the catalog is locked,
         *                                  content coordinates are exhausted,
         *                                  or persistence fails
         */
        Course addCourse(
                        long bootcampId,
                        String title,
                        String description,
                        int durationHours);

        /**
         * Adds a mentorship to an existing bootcamp catalog.
         *
         * <p>
         * The content identifier is generated within the bootcamp,
         * and the mentorship is appended to the end of the catalog.
         * </p>
         *
         * @param bootcampId  the positive bootcamp identifier
         * @param title       the mentorship title
         * @param description the mentorship description
         * @param date        the mentorship date
         * @return the stored mentorship with its assigned ID
         * @throws IllegalArgumentException if the bootcamp does not exist
         *                                  or the supplied arguments are invalid
         * @throws IllegalStateException    if the catalog is locked,
         *                                  content coordinates are exhausted,
         *                                  or persistence fails
         */
        Mentorship addMentorship(
                        long bootcampId,
                        String title,
                        String description,
                        LocalDate date);
}
