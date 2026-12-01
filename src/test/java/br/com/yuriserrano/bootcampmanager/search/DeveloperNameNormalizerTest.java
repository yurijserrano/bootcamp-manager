package br.com.yuriserrano.bootcampmanager.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;



class DeveloperNameNormalizerTest {

    @Test
    void shouldNormalizeCaseAndTrimOuterWhitespace() {
        assertEquals(
                "yuri serrano",
                DeveloperNameNormalizer.normalize("  YuRi Serrano  "));
    }

    @Test
    void shouldRemoveCommonPortugueseAccents() {
        assertEquals("joao",
                DeveloperNameNormalizer.normalize("João"));

        assertEquals("jose",
                DeveloperNameNormalizer.normalize("JOSÉ"));

        assertEquals("marcia",
                DeveloperNameNormalizer.normalize("Márcia"));

        assertEquals("conceicao",
                DeveloperNameNormalizer.normalize("Conceição"));
    }

    @Test
    void shouldHandleDecomposedUnicodeAccents() {
        assertEquals(
                "joao",
                DeveloperNameNormalizer.normalize("Joa\u0303o"));
    }

    @Test
    void shouldPreserveInternalSpacesAndPunctuation() {
        assertEquals(
                "ana maria-silva",
                DeveloperNameNormalizer.normalize(" Ana Maria-Silva "));
    }

    @Test
    void shouldAcceptSingleCharacterSearches() {
        assertEquals("j",
                DeveloperNameNormalizer.normalize("J"));

        assertEquals("a",
                DeveloperNameNormalizer.normalize("Á"));
    }

    @Test
    void shouldRejectNullOrBlankNames() {
        assertThrows(IllegalArgumentException.class,
                () -> DeveloperNameNormalizer.normalize(null));

        assertThrows(IllegalArgumentException.class,
                () -> DeveloperNameNormalizer.normalize(""));

        assertThrows(IllegalArgumentException.class,
                () -> DeveloperNameNormalizer.normalize("   "));
    }
}
