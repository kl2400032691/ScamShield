package com.scamshield.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.scamshield.config.AppProperties;
import com.scamshield.user.Role;
import com.scamshield.user.User;
import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private JwtService jwtServiceWithSecret(String secret) {
        AppProperties props = new AppProperties(
                new AppProperties.JwtProperties(secret, 60000),
                new AppProperties.CorsProperties(List.of()),
                new AppProperties.MlProperties("http://localhost:8000", 2000),
                new AppProperties.GeminiProperties("", "gemini-2.5-flash", 2000),
                new AppProperties.RateLimitProperties(10)
        );
        return new JwtService(props);
    }

    @Test
    void generatesAndValidatesTokenRoundTrip() throws Exception {
        JwtService jwtService = jwtServiceWithSecret("this_is_a_valid_test_secret_with_32_plus_bytes");
        User user = new User("Aarav", "aarav@example.com", "hashed", Role.USER);
        UUID id = UUID.randomUUID();
        Field idField = User.class.getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(user, id);

        String token = jwtService.generateToken(user);
        assertThat(jwtService.extractUserId(token)).contains(id);

        // Tampered token or different signing key must fail validation
        assertThat(jwtService.extractUserId(token + "tampered")).isEmpty();
        JwtService otherKey = jwtServiceWithSecret("another_completely_different_secret_32_plus_bytes");
        assertThat(otherKey.extractUserId(token)).isEmpty();
    }
}
