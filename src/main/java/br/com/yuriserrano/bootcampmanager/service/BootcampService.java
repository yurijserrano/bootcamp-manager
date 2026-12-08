package br.com.yuriserrano.bootcampmanager.service;

import java.time.Clock;
import java.time.LocalDate;

import java.util.List;

import java.util.Objects;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.repository.BootcampRepository;

/**
 * Handles bootcamp scheduling and business rules.
 */
public class BootcampService {

        private final Clock clock;
        private final BootcampRepository repository;

        /**
         * Creates a service with an externally supplied repository.
         *
         * @param clock      the clock used for date validation
         * @param repository the bootcamp storage dependency
         * @throws NullPointerException if an argument is null
         */
        public BootcampService(
                        Clock clock,
                        BootcampRepository repository) {

                this.clock = Objects.requireNonNull(
                                clock, "Clock cannot be null");

                this.repository = Objects.requireNonNull(
                                repository, "Repository cannot be null");
        }

        /**
         * Schedules and registers a bootcamp starting today or in the future.
         *
         * @param id          the bootcamp identifier
         * @param name        the bootcamp name
         * @param description the bootcamp description
         * @param startDate   the start date
         * @param endDate     the end date
         * @return the registered bootcamp
         * @throws IllegalArgumentException if the bootcamp data is invalid,
         *                                  the start date is in the past, or
         *                                  the ID is already registered
         * @throws IllegalStateException    if persistence fails
         */
        public Bootcamp scheduleBootcamp(
                        long id,
                        String name,
                        String description,
                        LocalDate startDate,
                        LocalDate endDate) {

                Bootcamp bootcamp = new Bootcamp(
                                id, name, description, startDate, endDate);

                if (bootcamp.getStartDate().isBefore(LocalDate.now(clock))) {
                        throw new IllegalArgumentException(
                                        "Bootcamp start date cannot be in the past");
                }

                repository.insert(bootcamp);

                return bootcamp;
        }

        /**
         * Schedules a bootcamp with an automatically assigned identifier.
         *
         * @param name        the bootcamp name
         * @param description the bootcamp description
         * @param startDate   the start date
         * @param endDate     the end date
         * @return the registered bootcamp with its assigned ID
         * @throws IllegalArgumentException if the bootcamp data is invalid
         *                                  or the start date is in the past
         * @throws IllegalStateException    if an identifier cannot be assigned
         *                                  or persistence fails
         */
        public Bootcamp scheduleBootcamp(
                        String name,
                        String description,
                        LocalDate startDate,
                        LocalDate endDate) {

                Bootcamp.validateDetails(
                                name, description, startDate, endDate);

                if (startDate.isBefore(LocalDate.now(clock))) {
                        throw new IllegalArgumentException(
                                        "Bootcamp start date cannot be in the past");
                }

                return repository.create(
                                name, description, startDate, endDate);
        }

        /**
         * Finds a registered bootcamp by its identifier.
         *
         * @param bootcampId the bootcamp identifier
         * @return the bootcamp, or an empty Optional if not found
         * @throws IllegalStateException if retrieval fails or stored data
         *                               is incompatible with the domain
         */
        public Optional<Bootcamp> findById(long bootcampId) {
                return repository.findById(bootcampId);
        }

        /**
         * Returns an unmodifiable list of registered bootcamps
         * in ascending ID order.
         *
         * @return the registered bootcamps
         * @throws IllegalStateException if retrieval fails or stored data
         *                               is incompatible with the domain
         */
        public List<Bootcamp> getBootcamps() {
                return repository.findAll();
        }

        /**
         * Adds a course to the catalog of a registered bootcamp.
         *
         * @param bootcampId    the positive bootcamp identifier
         * @param title         the course title
         * @param description   the course description
         * @param durationHours the course duration in hours
         * @return the registered course with its assigned ID
         * @throws IllegalArgumentException if the bootcamp does not exist
         *                                  or the supplied arguments are invalid
         * @throws IllegalStateException    if the catalog is locked,
         *                                  content coordinates are exhausted,
         *                                  or persistence fails
         */
        public Course addCourse(
                        long bootcampId,
                        String title,
                        String description,
                        int durationHours) {

                return repository.addCourse(
                                bootcampId,
                                title,
                                description,
                                durationHours);
        }

        /**
         * Adds a mentorship to the catalog of a registered bootcamp.
         *
         * @param bootcampId  the positive bootcamp identifier
         * @param title       the mentorship title
         * @param description the mentorship description
         * @param date        the mentorship date
         * @return the registered mentorship with its assigned ID
         * @throws IllegalArgumentException if the bootcamp does not exist
         *                                  or the supplied arguments are invalid
         * @throws IllegalStateException    if the catalog is locked,
         *                                  content coordinates are exhausted,
         *                                  or persistence fails
         */
        public Mentorship addMentorship(
                        long bootcampId,
                        String title,
                        String description,
                        LocalDate date) {

                return repository.addMentorship(
                                bootcampId,
                                title,
                                description,
                                date);
        }
}
