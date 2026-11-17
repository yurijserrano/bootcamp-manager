package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;

class EnrollmentServiceTest {
        private static final LocalDate START_DATE = LocalDate.of(2027, 1, 10);
        private static final LocalDate END_DATE = LocalDate.of(2027, 2, 10);

        private final EnrollmentService service = new EnrollmentService();

        private Developer createDeveloper(long id) {
                return new Developer(
                                id,
                                "Developer " + id,
                                "developer" + id + "@example.com");
        }

        private Bootcamp createBootcamp(long id) {
                Bootcamp bootcamp = new Bootcamp(
                                id, "Bootcamp " + id, "Java Training",
                                START_DATE, END_DATE);

                bootcamp.addContent(
                                new Course(
                                                100L + id, "Java Fundamentals",
                                                "Introduction to Java", 8)

                );

                return bootcamp;
        }

        @Test
        void shouldRegisterValidEnrollment() {
                Developer developer = createDeveloper(1L);
                Bootcamp bootcamp = createBootcamp(1L);

                Enrollment enrollment = service.enroll(
                                10L, developer, bootcamp);

                assertEquals(10L, enrollment.getId());
                assertSame(developer, enrollment.getDeveloper());
                assertSame(bootcamp, enrollment.getBootcamp());
                assertEquals(List.of(enrollment), service.getEnrollments());
        }

        @Test
        void shouldRejectDuplicateEnrollmentId() {
                service.enroll(
                                10L, createDeveloper(1L), createBootcamp(1L));

                assertThrows(IllegalArgumentException.class,
                                () -> service.enroll(
                                                10L, createDeveloper(2L), createBootcamp(2L)));

                assertEquals(1, service.getEnrollments().size());
        }

        @Test
        void shouldRejectDuplicateDeveloperInSameBootcamp() {
                service.enroll(
                                10L, createDeveloper(1L), createBootcamp(1L));

                assertThrows(IllegalArgumentException.class,
                                () -> service.enroll(
                                                11L, createDeveloper(1L), createBootcamp(1L)));

                assertEquals(1, service.getEnrollments().size());
        }

        @Test
        void shouldAllowDeveloperInDifferentBootcamps() {
                Developer developer = createDeveloper(1L);

                Enrollment first = service.enroll(
                                10L, developer, createBootcamp(1L));

                Enrollment second = service.enroll(
                                11L, developer, createBootcamp(2L));

                first.completeContent(101L);

                assertEquals(80L, first.getEarnedXp());
                assertEquals(0L, second.getEarnedXp());
                assertEquals(2, service.getEnrollments().size());
        }

        @Test
        void shouldAllowDifferentDevelopersInSameBootcamp() {
                Bootcamp bootcamp = createBootcamp(1L);

                Enrollment first = service.enroll(
                                10L, createDeveloper(1L), bootcamp);

                Enrollment second = service.enroll(
                                11L, createDeveloper(2L), bootcamp);

                assertSame(bootcamp, first.getBootcamp());
                assertSame(bootcamp, second.getBootcamp());
                assertEquals(List.of(first, second), service.getEnrollments());
        }

        @Test
        void shouldNotRegisterInvalidEnrollment() {
                Bootcamp emptyBootcamp = new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE);

                assertThrows(IllegalArgumentException.class,
                                () -> service.enroll(
                                                10L, createDeveloper(1L), emptyBootcamp));

                assertTrue(service.getEnrollments().isEmpty());
        }

        @Test
        void shouldReturnUnmodifiableEnrollmentSnapshot() {
                List<Enrollment> snapshot = service.getEnrollments();

                Enrollment enrollment = service.enroll(
                                10L, createDeveloper(1L), createBootcamp(1L));

                assertThrows(UnsupportedOperationException.class,
                                () -> snapshot.add(enrollment));

                assertTrue(snapshot.isEmpty());
                assertEquals(List.of(enrollment), service.getEnrollments());
        }

        @Test
        void shouldLockBootcampAfterSuccessfulEnrollment() {
                Bootcamp bootcamp = createBootcamp(1L);

                Enrollment enrollment = service.enroll(
                                10L, createDeveloper(1L), bootcamp);

                Course anotherCourse = new Course(
                                102L, "Advanced Java", "Advanced Topics", 10);

                assertThrows(IllegalStateException.class,
                                () -> bootcamp.addContent(anotherCourse));

                assertEquals(1, bootcamp.getContents().size());
                assertEquals(1, enrollment.getPendingContents().size());
        }

        @Test
        void shouldNotLockBootcampWhenRegistrationFails() {
                service.enroll(
                                10L, createDeveloper(1L), createBootcamp(1L));

                Bootcamp rejectedBootcamp = createBootcamp(2L);

                assertThrows(IllegalArgumentException.class,
                                () -> service.enroll(
                                                10L, createDeveloper(2L), rejectedBootcamp));

                rejectedBootcamp.addContent(
                                new Course(
                                                999L, "Advanced Java", "Advanced Topics", 10));

                assertEquals(2, rejectedBootcamp.getContents().size());
                assertEquals(1, service.getEnrollments().size());
        }

        @Test
        void shouldRejectDifferentBootcampInstanceWithSameId() {
                Bootcamp registeredBootcamp = createBootcamp(1L);

                service.enroll(
                                1L, createDeveloper(1L), registeredBootcamp);

                Bootcamp conflictingBootcamp = createBootcamp(1L);

                assertThrows(IllegalArgumentException.class,
                                () -> service.enroll(
                                                11L, createDeveloper(2L), conflictingBootcamp));

                assertEquals(1, service.getEnrollments().size());
        }

        @Test
        void shouldFindEnrollmentById() {
                Enrollment enrollment = service.enroll(
                                10L, createDeveloper(1L), createBootcamp(1L));

                Enrollment found = service.findById(10L).orElseThrow();

                assertSame(enrollment, found);
        }

        @Test
        void shouldReturnEmptyWhenEnrollmentIsNotFound() {
                assertTrue(service.findById(999L).isEmpty());
        }

        @Test
        void shouldCompleteContentThroughService() {
                Enrollment enrollment = service.enroll(
                                10L, createDeveloper(1L), createBootcamp(1L));

                service.completeContent(10L, 101L);

                assertEquals(1, enrollment.getCompletedContents().size());
                assertTrue(enrollment.getPendingContents().isEmpty());
                assertEquals(80L, enrollment.getEarnedXp());
        }

        @Test
        void shouldRejectCompletionForUnknownEnrollment() {
                Enrollment enrollment = service.enroll(
                                10L, createDeveloper(1L), createBootcamp(1L));

                assertThrows(IllegalArgumentException.class,
                                () -> service.completeContent(999L, 101L));

                assertEquals(0L, enrollment.getEarnedXp());
                assertEquals(1, enrollment.getPendingContents().size());
        }
}