package br.com.yuriserrano.bootcampmanager.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;

/**
 * Registers enrollments in memory and prevents duplicate registrations.
 */
public class EnrollmentService {

    private final Map<Long, Enrollment> enrollments = new LinkedHashMap<>();

    /**
     * Registers a developer in a bootcamp.
     *
     * @param id        the enrollment identifier
     * @param developer the developer to enroll
     * @param bootcamp  the target bootcamp
     * @return the registered enrollment
     * @throws IllegalArgumentException if the enrollment data is invalid,
     *         its ID is already registered, the developer is already enrolled
     *         in the bootcamp, or a different bootcamp instance with the same
     *         ID is already registered
     */
    public Enrollment enroll(long id, Developer developer, Bootcamp bootcamp) {
        Enrollment enrollment = new Enrollment(id, developer, bootcamp);

        if (enrollments.containsKey(id)) {
            throw new IllegalArgumentException(
                    "Enrollment ID is already registered");
        }

        for (Enrollment existing : enrollments.values()) {
            if (existing.getBootcamp().getId() == bootcamp.getId()) {
                if (existing.getDeveloper().getId() == developer.getId()) {
                    throw new IllegalArgumentException(
                            "Developer is already enrolled in this bootcamp");
                }

                if (existing.getBootcamp() != bootcamp) {
                    throw new IllegalArgumentException(
                            "A different bootcamp instance is already registered with this ID");
                }
            }
        }

        enrollments.put(id, enrollment);
        bootcamp.lockContents();

        return enrollment;
    }

    /**
     * Returns an unmodifiable snapshot of registered enrollments
     * in registration order.
     *
     * @return the registered enrollments
     */
    public List<Enrollment> getEnrollments() {
        return List.copyOf(enrollments.values());
    }
}
