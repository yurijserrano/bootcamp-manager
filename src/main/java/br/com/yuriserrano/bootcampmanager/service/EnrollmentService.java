package br.com.yuriserrano.bootcampmanager.service;

import java.util.List;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.ContentAlreadyCompletedException;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;

/**
 * Defines the contract for managing developer enrollments in bootcamps.
 */
public interface EnrollmentService {

    /**
     * Enrolls an existing developer in an existing bootcamp
     * using an automatically generated identifier.
     *
     * A successful enrollment locks the bootcamp's content catalog.
     *
     * @param developerId the persisted developer identifier
     * @param bootcampId  the persisted bootcamp identifier
     * @return the persisted enrollment with its assigned identifier
     * @throws IllegalArgumentException if an identifier is invalid,
     *                                  a related entity does not exist,
     *                                  the bootcamp is empty or has ended,
     *                                  or the developer is already enrolled
     *                                  in the bootcamp
     * @throws IllegalStateException    if persistence fails
     */
    Enrollment enroll(long developerId, long bootcampId);

    /**
     * Finds a persisted enrollment by its identifier.
     *
     * @param enrollmentId the enrollment identifier
     * @return the enrollment, or an empty Optional if not found
     * @throws IllegalStateException if persistence fails
     */
    Optional<Enrollment> findById(long enrollmentId);

    /**
     * Returns all persisted enrollments ordered by ascending ID,
     * including historical enrollments.
     *
     * The returned list is structurally unmodifiable.
     * Subsequent persistence operations do not update previously
     * returned snapshots.
     *
     * @return an unmodifiable list of enrollments, possibly empty
     * @throws IllegalStateException if persistence fails
     */
    List<Enrollment> getEnrollments();

    /**
     * Completes a content item in a persisted enrollment.
     *
     * @param enrollmentId the enrollment identifier
     * @param contentId    the content identifier to complete
     * @throws IllegalArgumentException if the enrollment or
     *                                  content is invalid
     * @throws ContentAlreadyCompletedException if the content is already completed
     * @throws IllegalStateException if persistence fails
     */
    void completeContent(long enrollmentId, long contentId);
}
