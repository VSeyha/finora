package com.finora.common.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Normalizes cloud-provider PostgreSQL URIs (e.g. Neon, Render, Railway) such as
 * {@code postgres://user:pass@host/db?sslmode=require} or
 * {@code postgresql://user:pass@host/db?sslmode=require} into a clean
 * {@code jdbc:postgresql://...} URL plus separate datasource credentials.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    static final String PROPERTY_SOURCE_NAME = "finoraNormalizedDatasource";

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String rawUrl = environment.getProperty("spring.datasource.url");
        if (rawUrl == null || rawUrl.isBlank()) {
            return;
        }

        Map<String, Object> normalized = normalize(rawUrl);
        if (!normalized.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, normalized));
        }
    }

    static Map<String, Object> normalize(String rawUrl) {
        String trimmed = rawUrl.trim();
        String uriCandidate;
        boolean alreadyJdbc = false;

        if (trimmed.startsWith("postgresql://") || trimmed.startsWith("postgres://")) {
            uriCandidate = trimmed;
        } else if (trimmed.startsWith("jdbc:postgresql://") || trimmed.startsWith("jdbc:postgres://")) {
            alreadyJdbc = true;
            uriCandidate = trimmed.substring("jdbc:".length());
        } else {
            return Map.of();
        }

        URI uri;
        try {
            uri = URI.create(uriCandidate);
        } catch (IllegalArgumentException ex) {
            return Map.of();
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return Map.of();
        }

        String rawUserInfo = uri.getRawUserInfo();
        boolean needsRewrite = !alreadyJdbc
                || trimmed.startsWith("jdbc:postgres://")
                || (rawUserInfo != null && !rawUserInfo.isBlank())
                || !trimmed.equals(rawUrl);

        if (!needsRewrite) {
            return Map.of();
        }

        StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://").append(host);
        if (uri.getPort() > 0) {
            jdbcUrl.append(':').append(uri.getPort());
        }
        String rawPath = uri.getRawPath();
        if (rawPath != null && !rawPath.isBlank()) {
            jdbcUrl.append(rawPath);
        }
        String rawQuery = uri.getRawQuery();
        if (rawQuery != null && !rawQuery.isBlank()) {
            jdbcUrl.append('?').append(rawQuery);
        }

        Map<String, Object> overrides = new LinkedHashMap<>();
        overrides.put("spring.datasource.url", jdbcUrl.toString());

        if (rawUserInfo != null && !rawUserInfo.isBlank()) {
            int colonIdx = rawUserInfo.indexOf(':');
            if (colonIdx >= 0) {
                String user = decode(rawUserInfo.substring(0, colonIdx));
                String pass = decode(rawUserInfo.substring(colonIdx + 1));
                if (!user.isEmpty()) {
                    overrides.put("spring.datasource.username", user);
                }
                if (!pass.isEmpty()) {
                    overrides.put("spring.datasource.password", pass);
                }
            } else {
                String user = decode(rawUserInfo);
                if (!user.isEmpty()) {
                    overrides.put("spring.datasource.username", user);
                }
            }
        }

        return overrides;
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
