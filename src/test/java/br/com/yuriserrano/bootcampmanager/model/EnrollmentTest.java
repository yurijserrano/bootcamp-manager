package br.com.yuriserrano.bootcampmanager.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class EnrollmentTest {

    private static final LocalDate START_DATE = LocalDate.of(2027, 1, 10);
    private static final LocalDate END_DATE = LocalDate.of(2027, 2, 10);

    private Developer createDeveloper() {
        return new Developer(
            1L, "Yuri Serrano", "yuri@example.com"
        );
    }

    private Bootcamp createBootcampWithContent() {
        Bootcamp bootcamp = new Bootcamp(
            2L, "Java Developer", "Java Training",
            START_DATE, END_DATE
        );

        bootcamp.addContent(
            new Course(3L, "Java Fundamentals", "Introduction to Java", 8)
        );

        return bootcamp;
    }

    private Enrollment createEnrollmentWithTwoContents() {
        Bootcamp bootcamp = createBootcampWithContent();

        bootcamp.addContent(
            new Mentorship(
                4L, "Java Mentorship", "Java Q&A", START_DATE
            )
        );

        return new Enrollment(42L, createDeveloper(), bootcamp);
    }

    @Test
    void shouldCreateEnrollmentWithValidData() {
        Developer developer = createDeveloper();
        Bootcamp bootcamp = createBootcampWithContent();

        Enrollment enrollment = new Enrollment(
            42L, developer, bootcamp
        );

        assertEquals(42L, enrollment.getId());
        assertSame(developer, enrollment.getDeveloper());
        assertSame(bootcamp, enrollment.getBootcamp());
    }

    @Test
    void shouldRejectNonPositiveId() {
        Developer developer = createDeveloper();
        Bootcamp bootcamp = createBootcampWithContent();

        assertThrows(IllegalArgumentException.class,
            () -> new Enrollment(0L, developer, bootcamp));

        assertThrows(IllegalArgumentException.class,
            () -> new Enrollment(-1L, developer, bootcamp));
    }

    @Test
    void shouldRejectNullDeveloper() {
        Bootcamp bootcamp = createBootcampWithContent();

        assertThrows(IllegalArgumentException.class,
            () -> new Enrollment(1L, null, bootcamp));
    }

    @Test
    void shouldRejectNullBootcamp() {
        Developer developer = createDeveloper();

        assertThrows(IllegalArgumentException.class,
            () -> new Enrollment(1L, developer, null));
    }

    @Test
    void shouldRejectBootcampWithoutContents() {
        Developer developer = createDeveloper();

        Bootcamp bootcamp = new Bootcamp(
            2L, "Java Developer", "Java Training",
            START_DATE, END_DATE
        );

        assertThrows(IllegalArgumentException.class,
            () -> new Enrollment(1L, developer, bootcamp));
    }

    @Test
    void shouldStartWithAllPendingAndZeroXp() {
        Enrollment enrollment = createEnrollmentWithTwoContents();

        assertTrue(enrollment.getCompletedContents().isEmpty());
        assertEquals(2, enrollment.getPendingContents().size());
        assertEquals(0L, enrollment.getEarnedXp());
    }

    @Test
    void shouldCompleteContentAndEarnXp() {
        Enrollment enrollment = createEnrollmentWithTwoContents();

        enrollment.completeContent(3L);

        assertEquals(1, enrollment.getCompletedContents().size());
        assertEquals(3L, enrollment.getCompletedContents().get(0).getId());
        assertEquals(4L, enrollment.getPendingContents().get(0).getId());
        assertEquals(80L, enrollment.getEarnedXp());
    }

    @Test
    void shouldAccumulateXpAndPreserveContentOrder() {
        Enrollment enrollment = createEnrollmentWithTwoContents();

        enrollment.completeContent(4L);
        enrollment.completeContent(3L);

        List<Content> completed = enrollment.getCompletedContents();

        assertEquals(2, completed.size());
        assertEquals(3L, completed.get(0).getId());
        assertEquals(4L, completed.get(1).getId());
        assertTrue(enrollment.getPendingContents().isEmpty());
        assertEquals(110L, enrollment.getEarnedXp());
    }

    @Test
    void shouldRejectContentOutsideBootcamp() {
        Enrollment enrollment = createEnrollmentWithTwoContents();

        assertThrows(IllegalArgumentException.class,
            () -> enrollment.completeContent(999L));

        assertTrue(enrollment.getCompletedContents().isEmpty());
        assertEquals(0L, enrollment.getEarnedXp());
    }

    @Test
    void shouldRejectDuplicateCompletionWithoutAdditionalXp() {
        Enrollment enrollment = createEnrollmentWithTwoContents();

        enrollment.completeContent(3L);

        assertThrows(IllegalStateException.class,
            () -> enrollment.completeContent(3L));

        assertEquals(1, enrollment.getCompletedContents().size());
        assertEquals(80L, enrollment.getEarnedXp());
    }

    @Test
    void shouldReturnUnmodifiableProgressSnapshots() {
        Enrollment enrollment = createEnrollmentWithTwoContents();

        List<Content> pendingSnapshot = enrollment.getPendingContents();

        assertThrows(UnsupportedOperationException.class,
            () -> pendingSnapshot.clear());

        enrollment.completeContent(3L);

        List<Content> completedSnapshot = enrollment.getCompletedContents();

        assertThrows(UnsupportedOperationException.class,
            () -> completedSnapshot.clear());

        enrollment.completeContent(4L);

        assertEquals(2, pendingSnapshot.size());
        assertEquals(1, completedSnapshot.size());
        assertTrue(enrollment.getPendingContents().isEmpty());
        assertEquals(2, enrollment.getCompletedContents().size());
    }
}
