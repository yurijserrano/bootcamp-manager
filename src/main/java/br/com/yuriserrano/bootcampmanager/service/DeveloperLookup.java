package br.com.yuriserrano.bootcampmanager.service;

import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Developer;

/**
 * Defines the contract for finding developers.
 */
@FunctionalInterface
public interface DeveloperLookup {

    /**
     * Finds a developer by identifier.
     *
     * @param id the positive developer identifier
     * @return the developer, or an empty Optional if not found
     * @throws IllegalArgumentException if the identifier is non-positive
     * @throws IllegalStateException    if the lookup cannot be completed
     */
    Optional<Developer> findById(long id);
}
