package br.com.yuriserrano.bootcampmanager.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CourseTest {

        @Test
        void shouldValidateCourseDurationIndependently() {
                Course.validateDurationHours(1);
                Course.validateDurationHours(214_748_364);

                IllegalArgumentException zeroDuration = assertThrows(
                                IllegalArgumentException.class,
                                () -> Course.validateDurationHours(0));

                assertEquals(
                                "Course duration must be positive",
                                zeroDuration.getMessage());

                assertThrows(
                                IllegalArgumentException.class,
                                () -> Course.validateDurationHours(-1));

                IllegalArgumentException excessiveDuration = assertThrows(
                                IllegalArgumentException.class,
                                () -> Course.validateDurationHours(214_748_365));

                assertEquals(
                                "Course duration exceeds the maximum supported hours",
                                excessiveDuration.getMessage());

                assertThrows(
                                IllegalArgumentException.class,
                                () -> Course.validateDurationHours(Integer.MAX_VALUE));
        }

        @Test
        void shouldCalculateXpBasedOnDuration() {
                Course course = new Course(
                                1L, "Java Fundamentals", "Introduction to Java", 8);

                assertEquals(80, course.calculateXp());
        }

        @Test
        void shouldRejectNonPositiveDuration() {
                assertThrows(IllegalArgumentException.class,
                                () -> new Course(1L, "Java", "Java course", 0));

                assertThrows(IllegalArgumentException.class,
                                () -> new Course(1L, "Java", "Java course", -5));
        }

        @Test
        void shouldCalculateXpForMaximumSupportedDuration() {
                Course course = new Course(
                                1L,
                                "Java Developer",
                                "Java Training",
                                214_748_364);

                assertEquals(214_748_364, course.getDurationHours());
                assertEquals(2_147_483_640, course.calculateXp());
        }

        @Test
        void shouldRejectDurationThatWouldCauseXpOverflow() {
                assertThrows(
                                IllegalArgumentException.class,
                                () -> new Course(
                                                1L,
                                                "Java Developer",
                                                "Java Training",
                                                214_748_365));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> new Course(
                                                2L,
                                                "Java Advanced",
                                                "Advanced Java Training",
                                                Integer.MAX_VALUE));
        }
}
