package com.finora.common.config;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

/**
 * Deserializes ISO LocalDateTime ("2026-12-30T09:30" or "2026-12-30T09:30:00"),
 * OffsetDateTime ("2026-12-30T09:30:00Z"), or legacy LocalDate ("2026-12-30")
 * into {@link LocalDateTime}.
 */
public class FlexibleLocalDateTimeDeserializer extends JsonDeserializer<LocalDateTime> {

    @Override
    public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        String text = p.getValueAsString();
        if (text == null || text.isBlank()) {
            return null;
        }
        String trimmed = text.trim();
        if (trimmed.length() == 10 && !trimmed.contains("T")) {
            return LocalDate.parse(trimmed).atStartOfDay();
        }
        String normalized = trimmed.contains(" ") && !trimmed.contains("T")
                ? trimmed.replace(' ', 'T')
                : trimmed;
        try {
            return LocalDateTime.parse(normalized);
        } catch (DateTimeParseException ex) {
            return OffsetDateTime.parse(normalized).toLocalDateTime();
        }
    }
}
