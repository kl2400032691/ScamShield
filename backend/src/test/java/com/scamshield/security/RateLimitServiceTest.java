package com.scamshield.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.scamshield.common.ApiException;
import com.scamshield.config.AppProperties;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class RateLimitServiceTest {

    @Test
    void allowsRequestsUpToLimitThenThrows429() {
        AppProperties props = new AppProperties(
                new AppProperties.JwtProperties("12345678901234567890123456789012", 60000),
                new AppProperties.CorsProperties(List.of("http://localhost:5173")),
                new AppProperties.MlProperties("http://localhost:8000", 2000),
                new AppProperties.GeminiProperties("", "gemini-2.5-flash", 2000),
                new AppProperties.RateLimitProperties(2)
        );
        RateLimitService limiter = new RateLimitService(props);
        UUID userId = UUID.randomUUID();

        assertThatCode(() -> limiter.checkScanAllowed(userId)).doesNotThrowAnyException();
        assertThatCode(() -> limiter.checkScanAllowed(userId)).doesNotThrowAnyException();

        assertThatThrownBy(() -> limiter.checkScanAllowed(userId))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.TOO_MANY_REQUESTS);
    }
}
