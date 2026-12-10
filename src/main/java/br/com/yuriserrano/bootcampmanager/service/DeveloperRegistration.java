package br.com.yuriserrano.bootcampmanager.service;

import br.com.yuriserrano.bootcampmanager.model.Developer;

/**
 * Defines operations for registering developers.
 */
public interface DeveloperRegistration {

    /**
     * Registers a developer with an automatically generated ID.
     *
     * @param name  the developer name
     * @param email the developer email
     * @return the registered developer
     * @throws DeveloperEmailAlreadyRegisteredException if the email is already registered
     * @throws IllegalArgumentException if the data is invalid
     * @throws IllegalStateException    if persistence fails
     */
    Developer register(String name, String email);
}
