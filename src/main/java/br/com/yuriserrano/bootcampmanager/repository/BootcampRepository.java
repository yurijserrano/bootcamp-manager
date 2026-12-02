package br.com.yuriserrano.bootcampmanager.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;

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
}
