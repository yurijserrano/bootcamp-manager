package br.com.yuriserrano.bootcampmanager.service;

import java.time.Clock;
import java.time.LocalDate;

import java.util.List;

import java.util.Objects;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.repository.BootcampRepository;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;

/**
 * Handles bootcamp scheduling and business rules.
 */
public class BootcampService {

    private final Clock clock;
    private final BootcampRepository repository;

    /**
     * Creates a service with in-memory storage.
     *
     * @param clock the clock used for date validation
     * @throws NullPointerException if clock is null
     */
    public BootcampService(Clock clock) {
        this(clock, new InMemoryBootcampRepository());
    }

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
     */
    public Optional<Bootcamp> findById(long bootcampId) {
        return repository.findById(bootcampId);
    }

    /**
     * Returns an unmodifiable snapshot of registered bootcamps
     * in ascending ID order.
     *
     * @return the registered bootcamps
     */
    public List<Bootcamp> getBootcamps() {
        return repository.findAll();
    }
}
