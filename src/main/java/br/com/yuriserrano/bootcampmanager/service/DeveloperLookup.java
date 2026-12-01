package br.com.yuriserrano.bootcampmanager.service;

import java.util.List;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Developer;

/**
 * Defines operations for looking up developers.
 */
public interface DeveloperLookup {

    /**
     * Finds a developer by ID.
     *
     * @param id the developer identifier
     * @return the developer, or an empty Optional if absent
     */
    Optional<Developer> findById(long id);

    /**
     * Finds developers by full or partial name.
     *
     * @param name the search fragment
     * @return matching developers in search order
     */
    List<Developer> findByName(String name);
}
