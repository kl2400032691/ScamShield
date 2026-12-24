package com.scamshield.ml;

import com.scamshield.common.ApiException;
import com.scamshield.ml.MlDtos.MlAnalyzeRequest;
import com.scamshield.ml.MlDtos.MlAnalyzeResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls the internal Python FastAPI ML service over HTTP.
 * Converts network/timeout/5xx errors into a clean 503 response.
 */
@Component
public class MlClient {

    private static final Logger log = LoggerFactory.getLogger(MlClient.class);
    private final RestClient mlRestClient;

    public MlClient(@Qualifier("mlRestClient") RestClient mlRestClient) {
        this.mlRestClient = mlRestClient;
    }

    public MlAnalyzeResponse analyzeText(String maskedText, String language) {
        try {
            MlAnalyzeResponse response = mlRestClient.post()
                    .uri("/analyze")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new MlAnalyzeRequest(maskedText, language))
                    .retrieve()
                    .body(MlAnalyzeResponse.class);

            if (response == null) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ML service returned an empty response.");
            }
            return response;
        } catch (RestClientException ex) {
            log.error("Failed to call ML service: {}", ex.getMessage());
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Scam analysis service is temporarily unavailable. Please try again shortly."
            );
        }
    }
}
