package br.com.yuriserrano.bootcampmanager.repository;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;

/**
 * Stores bootcamps in memory and lists them in ascending ID order.
 */
public final class InMemoryBootcampRepository
        implements BootcampRepository {

    private final Map<Long, Bootcamp> bootcamps = new LinkedHashMap<>();

    /**
     * Stores a bootcamp unless its identifier already exists.
     *
     * @param bootcamp the bootcamp to store
     * @throws NullPointerException     if bootcamp is null
     * @throws IllegalArgumentException if the ID is already registered
     */
    @Override
    public void insert(Bootcamp bootcamp) {
        Objects.requireNonNull(bootcamp, "Bootcamp cannot be null");

        if (bootcamps.putIfAbsent(
                bootcamp.getId(), bootcamp) != null) {

            throw new IllegalArgumentException(
                    "Bootcamp ID is already registered");
        }
    }

    /**
     * Finds a stored bootcamp by its identifier.
     *
     * @param id the bootcamp identifier
     * @return the bootcamp, or an empty Optional if not found
     */
    @Override
    public Optional<Bootcamp> findById(long id) {
        return Optional.ofNullable(bootcamps.get(id));
    }

    /**
     * Returns an unmodifiable snapshot ordered by ascending ID.
     *
     * @return the stored bootcamps ordered by ID
     */
    @Override
    public List<Bootcamp> findAll() {
        return bootcamps.values()
                .stream()
                .sorted(Comparator.comparingLong(Bootcamp::getId))
                .toList();
    }
}
