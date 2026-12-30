package com.finora.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class FlexibleLocalDateTimeDeserializerTest {

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    record Wrapper(@JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class) LocalDateTime dt) {}

    @Test
    void parsesHtmlDateTimeLocalIsoAndLegacyDate() throws Exception {
        assertThat(mapper.readValue("{\"dt\":\"2026-12-30T09:30\"}", Wrapper.class).dt())
                .isEqualTo(LocalDateTime.of(2026, 12, 30, 9, 30, 0));

        assertThat(mapper.readValue("{\"dt\":\"2026-12-30T09:30:45\"}", Wrapper.class).dt())
                .isEqualTo(LocalDateTime.of(2026, 12, 30, 9, 30, 45));

        assertThat(mapper.readValue("{\"dt\":\"2026-12-30T09:30:00Z\"}", Wrapper.class).dt())
                .isEqualTo(LocalDateTime.of(2026, 12, 30, 9, 30, 0));

        assertThat(mapper.readValue("{\"dt\":\"2026-12-30\"}", Wrapper.class).dt())
                .isEqualTo(LocalDateTime.of(2026, 12, 30, 0, 0, 0));
    }
}
