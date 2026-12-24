package com.scamshield.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Strongly-typed configuration bound to the "scamshield.*" keys in application.yml.
 */
@ConfigurationProperties(prefix = "scamshield")
public record AppProperties(
        JwtProperties jwt,
        CorsProperties cors,
        MlProperties ml,
        GeminiProperties gemini,
        RateLimitProperties rateLimit
) {
    public record JwtProperties(String secret, long expirationMs) {}

    public record CorsProperties(List<String> allowedOrigins) {}

    public record MlProperties(String baseUrl, int timeoutMs) {}

    public record GeminiProperties(String apiKey, String model, int timeoutMs) {}

    public record RateLimitProperties(int scansPerMinute) {}
}
