package br.com.yuriserrano.bootcampmanager.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;

class InMemoryBootcampRepositoryTest {

        private static final LocalDate START_DATE = LocalDate.of(2027, 1, 10);

        private static final LocalDate END_DATE = LocalDate.of(2027, 2, 10);

        @Test
        void shouldGenerateIdsAfterExplicitlyAssignedIds() {

                InMemoryBootcampRepository repository = new InMemoryBootcampRepository();

                repository.insert(new Bootcamp(
                                20L, "Existing", "Existing Training",
                                START_DATE, END_DATE));

                Bootcamp first = repository.create(
                                "  Java Bootcamp  ",
                                "  Java Training  ",
                                START_DATE,
                                END_DATE);

                Bootcamp second = repository.create(
                                "Spring Boot",
                                "Backend Training",
                                START_DATE,
                                END_DATE);

                assertEquals(21L, first.getId());
                assertEquals(22L, second.getId());

                assertEquals("Java Bootcamp", first.getName());
                assertEquals("Java Training", first.getDescription());

                assertEquals(
                                List.of(20L, 21L, 22L),
                                repository.findAll().stream()
                                                .map(Bootcamp::getId)
                                                .toList());
        }

        @Test
        void shouldRejectInvalidDetailsWithoutConsumingId() {

                InMemoryBootcampRepository repository = new InMemoryBootcampRepository();

                assertThrows(IllegalArgumentException.class,
                                () -> repository.create(
                                                "   ",
                                                "Training",
                                                START_DATE,
                                                END_DATE));

                assertTrue(repository.findAll().isEmpty());

                Bootcamp valid = repository.create(
                                "Java Bootcamp",
                                "Java Training",
                                START_DATE,
                                END_DATE);

                assertEquals(1L, valid.getId());
        }

        @Test
        void shouldRejectGeneratedIdWhenMaximumIdIsReached() {

                InMemoryBootcampRepository repository = new InMemoryBootcampRepository();

                repository.insert(new Bootcamp(
                                Long.MAX_VALUE,
                                "Existing",
                                "Existing Training",
                                START_DATE,
                                END_DATE));

                assertThrows(IllegalStateException.class,
                                () -> repository.create(
                                                "Java Bootcamp",
                                                "Java Training",
                                                START_DATE,
                                                END_DATE));

                assertEquals(1, repository.findAll().size());
        }

}
