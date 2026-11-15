package br.com.yuriserrano.bootcampmanager.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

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
}
