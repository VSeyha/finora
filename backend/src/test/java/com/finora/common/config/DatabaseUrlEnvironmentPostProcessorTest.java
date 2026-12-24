package com.finora.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

class DatabaseUrlEnvironmentPostProcessorTest {

    @Test
    void convertsNeonPostgresqlUriWithEmbeddedCredentials() {
        MockEnvironment env = new MockEnvironment();
        env.getPropertySources().addLast(new MapPropertySource("test", Map.of(
                "spring.datasource.url",
                "postgresql://neondb_owner:p%40ssw0rd@ep-cool-123.ap-southeast-1.aws.neon.tech/neondb?sslmode=require"
        )));

        new DatabaseUrlEnvironmentPostProcessor().postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://ep-cool-123.ap-southeast-1.aws.neon.tech/neondb?sslmode=require");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("neondb_owner");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("p@ssw0rd");
    }

    @Test
    void convertsRenderShortPostgresUriWithPort() {
        MockEnvironment env = new MockEnvironment();
        env.getPropertySources().addLast(new MapPropertySource("test", Map.of(
                "spring.datasource.url",
                "postgres://finora_user:secret123@dpg-abc123-a.singapore-postgres.render.com:5432/finora"
        )));

        new DatabaseUrlEnvironmentPostProcessor().postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://dpg-abc123-a.singapore-postgres.render.com:5432/finora");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("finora_user");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("secret123");
    }

    @Test
    void extractsEmbeddedCredentialsEvenWhenJdbcPrefixWasManuallyAdded() {
        MockEnvironment env = new MockEnvironment();
        env.getPropertySources().addLast(new MapPropertySource("test", Map.of(
                "spring.datasource.url",
                "jdbc:postgresql://neondb_owner:secret@ep-host.neon.tech/neondb?sslmode=require"
        )));

        new DatabaseUrlEnvironmentPostProcessor().postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://ep-host.neon.tech/neondb?sslmode=require");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("neondb_owner");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("secret");
    }

    @Test
    void leavesCleanJdbcUrlUntouched() {
        Map<String, Object> result = DatabaseUrlEnvironmentPostProcessor.normalize(
                "jdbc:postgresql://localhost:5433/finora"
        );

        assertThat(result).isEmpty();
    }
}
