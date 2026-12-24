package com.scamshield.config;

import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * HTTP clients with explicit timeouts so a slow ML service or Gemini API
 * can never hang Spring Boot request threads indefinitely.
 */
@Configuration
public class RestClientConfig {

    @Bean("mlRestClient")
    public RestClient mlRestClient(AppProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(properties.ml().timeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(properties.ml().timeoutMs()));
        return RestClient.builder()
                .baseUrl(properties.ml().baseUrl())
                .requestFactory(factory)
                .build();
    }

    @Bean("geminiRestClient")
    public RestClient geminiRestClient(AppProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(properties.gemini().timeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(properties.gemini().timeoutMs()));
        return RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com")
                .requestFactory(factory)
                .build();
    }
}
