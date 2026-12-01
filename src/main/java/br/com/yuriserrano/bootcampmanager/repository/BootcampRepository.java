package br.com.yuriserrano.bootcampmanager.repository;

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
     * Returns a snapshot of stored bootcamps in registration order.
     *
     * @return the registered bootcamps
     */
    List<Bootcamp> findAll();
}
