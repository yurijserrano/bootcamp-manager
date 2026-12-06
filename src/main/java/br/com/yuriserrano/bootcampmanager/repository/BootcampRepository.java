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
         */
        void insert(Bootcamp bootcamp);

        /**
         * Finds a bootcamp by its identifier.
         *
         * @param id the bootcamp identifier
         * @return the bootcamp, or an empty Optional if not found
         */
        Optional<Bootcamp> findById(long id);

        /**
         * Returns an unmodifiable snapshot of stored bootcamps
         * ordered by ascending ID.
         *
         * @return the registered bootcamps ordered by ID
         */
        List<Bootcamp> findAll();

        /**
         * Creates and stores a bootcamp with an automatically assigned ID.
         *
         * @param name        the bootcamp name
         * @param description the bootcamp description
         * @param startDate   the start date
         * @param endDate     the end date
         * @return the stored bootcamp with its assigned ID
         * @throws IllegalArgumentException if the bootcamp details are invalid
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
