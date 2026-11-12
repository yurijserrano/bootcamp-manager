package br.com.yuriserrano.bootcampmanager.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CourseTest {

    @Test
    void shouldCalculateXpBasedOnDuration() {
        Course course = new Course(
           1L, "Java Fundamentals", "Introduction to Java", 8
        );

        assertEquals(80, course.calculateXp());
    }

    @Test
    void shouldRejectNonPositiveDuration() {
        assertThrows(IllegalArgumentException.class,
            () -> new Course(1L, "Java", "Java course", 0));

        assertThrows(IllegalArgumentException.class,
            () -> new Course(1L, "Java", "Java course", -5));
    }
}
