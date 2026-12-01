package io.picstr.app.view;

import java.time.Month;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Map;

import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * View helpers, available in templates as {@code @fmt}.
 */
@Component("fmt")
public class Formatters {

    private static final String[] UNITS = {"B", "KB", "MB", "GB", "TB"};
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Map<String, Map<String, String>>> METADATA = new TypeReference<>() {
    };

    public String bytes(long size) {
        if (size < 1024) {
            return size + " B";
        }
        double value = size;
        int unit = 0;
        while (value >= 1024 && unit < UNITS.length - 1) {
            value /= 1024;
            unit++;
        }
        Locale locale = LocaleContextHolder.getLocale();
        return String.format(locale, "%.1f %s", value, UNITS[unit]);
    }

    /** Photo.metadataJson as {directory: {tag: description}}; empty if there is none. */
    public Map<String, Map<String, String>> metadata(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return JSON.readValue(json, METADATA);
        } catch (JacksonException e) {
            return Map.of();
        }
    }

    /** Month name (1 = January) in the current locale. */
    public String monthName(int month) {
        return Month.of(month).getDisplayName(TextStyle.FULL_STANDALONE, LocaleContextHolder.getLocale());
    }
}
