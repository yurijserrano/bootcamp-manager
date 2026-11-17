package br.com.yuriserrano.bootcampmanager.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;

/**
 * Handles bootcamp scheduling and in-memory registration.
 */
public class BootcampService {

    private final Clock clock;
    private final Map<Long, Bootcamp> bootcamps = new LinkedHashMap<>();

    /**
     * Creates a service using the specified clock.
     *
     * @param clock the clock used for date validation
     * @throws NullPointerException if clock is null
     */
    public BootcampService(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "Clock cannot be null");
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
     *                                  the start date is in the past, or the ID is
     *                                  already registered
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

        if (bootcamps.putIfAbsent(id, bootcamp) != null) {
            throw new IllegalArgumentException(
                    "Bootcamp ID is already registered");
        }

        return bootcamp;
    }

    /**
     * Finds a registered bootcamp by its identifier.
     *
     * @param bootcampId the bootcamp identifier
     * @return an Optional containing the bootcamp, or empty if not found
     */
    public Optional<Bootcamp> findById(long bootcampId) {
        return Optional.ofNullable(bootcamps.get(bootcampId));
    }

    /**
     * Returns an unmodifiable snapshot of registered bootcamps
     * in registration order.
     *
     * @return the registered bootcamps
     */
    public List<Bootcamp> getBootcamps() {
        return List.copyOf(bootcamps.values());
    }

}
