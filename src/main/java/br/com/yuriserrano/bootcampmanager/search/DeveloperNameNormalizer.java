package br.com.yuriserrano.bootcampmanager.search;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Normalizes developer names for case- and accent-insensitive searches.
 */
public final class DeveloperNameNormalizer {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");

    private DeveloperNameNormalizer() {
    }

    /**
     * Normalizes a name for searching without modifying its original value.
     *
     * @param name the non-blank name or search fragment
     * @return the normalized search text
     * @throws IllegalArgumentException if name is null or blank
     */
    public static String normalize(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Developer name cannot be blank");
        }

        String decomposed = Normalizer.normalize(
                name.strip(), Normalizer.Form.NFD);

        String withoutAccents = DIACRITICS.matcher(decomposed)
                .replaceAll("");

        return withoutAccents.toLowerCase(Locale.ROOT);
    }

}
