package br.com.yuriserrano.bootcampmanager.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ContentTest {

    @Test
    void shouldRejectNonPositiveId() {
        assertThrows(IllegalArgumentException.class,
            () -> new TestContent(0L, "Java", "Java course"));

        assertThrows(IllegalArgumentException.class,
            () -> new TestContent(-1L, "Java", "Java course"));
    }

    @Test
    void shouldRejectNullOrBlankTitle() {
        assertThrows(IllegalArgumentException.class,
            () -> new TestContent(1L, null, "Java course"));

        assertThrows(IllegalArgumentException.class,
            () -> new TestContent(1L, "   ", "Java course"));
    }

    @Test
    void shouldRejectNullOrBlankDescription() {
        assertThrows(IllegalArgumentException.class,
            () -> new TestContent(1L, "Java", null));

        assertThrows(IllegalArgumentException.class,
            () -> new TestContent(1L, "Java", ""));

        assertThrows(IllegalArgumentException.class,
            () -> new TestContent(1L, "Java", "   "));
    }

    @Test
    void shouldTrimTitleAndDescription() {
        Content content = new TestContent(
            1L, "  Java  ", "  Java course  "
        );

        assertEquals("Java", content.getTitle());
        assertEquals("Java course", content.getDescription());
    }

    @Test
    void shouldPreserveContentId() {
        Content content = new TestContent(
            42L, "Java", "Java course"
        );

        assertEquals(42L, content.getId());
    }


    /**
     * Concrete test implementation used to exercise {@link Content}
     */
    private static final class TestContent extends Content {
        private TestContent(long id, String title, String description) {
            super(id, title, description);
        }

        @Override
        public int calculateXp() {
            return 0;
        }
    }
}
