package br.com.yuriserrano.bootcampmanager.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DeveloperTest {

    @Test
    void shouldCreateDeveloperWithValidData() {
        Developer developer = new Developer(
            42L, "  Yuri Serrano  ", "  yuri@example.com  "
        );

        assertEquals(42L, developer.getId());
        assertEquals("Yuri Serrano", developer.getName());
        assertEquals("yuri@example.com", developer.getEmail());
    }

    @Test
    void shouldRejectNonPositiveId() {
        assertThrows(IllegalArgumentException.class,
            () -> new Developer(0L, "Yuri", "yuri@example.com"));

        assertThrows(IllegalArgumentException.class,
            () -> new Developer(-1L, "Yuri", "yuri@example.com"));
    }

    @Test
    void shouldRejectNullOrBlankName() {
        assertThrows(IllegalArgumentException.class,
            () -> new Developer(1L, null, "yuri@example.com"));

        assertThrows(IllegalArgumentException.class,
            () -> new Developer(1L, "", "yuri@example.com"));

        assertThrows(IllegalArgumentException.class,
            () -> new Developer(1L, "  ", "yuri@example.com"));
    }

    @Test
    void shouldRejectNullOrBlankEmail() {
        assertThrows(IllegalArgumentException.class,
            () -> new Developer(1L, "Yuri", null));

        assertThrows(IllegalArgumentException.class,
            () -> new Developer(1L, "Yuri", ""));

        assertThrows(IllegalArgumentException.class,
            () -> new Developer(1L, "Yuri", "  "));
    }
}
