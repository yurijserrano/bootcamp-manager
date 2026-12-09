package br.com.yuriserrano.bootcampmanager.support;

import java.util.List;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.service.EnrollmentService;

/**
 * Provides an enrollment service for tests that must not
 * perform enrollment operations.
 */
public final class UnusedEnrollmentService implements EnrollmentService {

    @Override
    public Enrollment enroll(long developerId, long bootcampId) {
        throw new AssertionError("Unexpected enrollment creation");
    }

    @Override
    public Optional<Enrollment> findById(long enrollmentId) {
        throw new AssertionError("Unexpected enrollment lookup");
    }

    @Override
    public List<Enrollment> getEnrollments() {
        throw new AssertionError("Unexpected enrollment listing");
    }

    @Override
    public void completeContent(long enrollmentId, long contentId) {
        throw new AssertionError("Unexpected content completion");
    }
}