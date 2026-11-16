package br.com.yuriserrano.bootcampmanager.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;

/**
 * Handles bootcamp scheduling operations.
 */
public class BootcampService {

    private final Clock clock;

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
     * Creates a bootcamp scheduled to start today or in the future.
     *
     * @param id          the bootcamp identifier
     * @param name        the bootcamp name
     * @param description the bootcamp description
     * @param startDate   the start date
     * @param endDate     the end date
     * @return the newly scheduled bootcamp
     * @throws IllegalArgumentException if the bootcamp data is invalid
     *                                  or the start date is in the past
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

        return bootcamp;
    }

}
