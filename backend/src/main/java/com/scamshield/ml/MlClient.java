package com.scamshield.ml;

import com.scamshield.common.ApiException;
import com.scamshield.ml.MlDtos.MlAnalyzeRequest;
import com.scamshield.ml.MlDtos.MlAnalyzeResponse;
import com.scamshield.ml.MlDtos.MlOcrResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpStatusCodeException;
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

    /**
     * Sends screenshot bytes to the ML service for in-memory OCR.
     * The image is not persisted by either service.
     */
    public MlOcrResponse extractScreenshotText(byte[] imageBytes, String filename) {
        ByteArrayResource file = new ByteArrayResource(imageBytes) {
            @Override
            public String getFilename() {
                return filename == null || filename.isBlank() ? "screenshot.png" : filename;
            }
        };

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", file);

        try {
            MlOcrResponse response = mlRestClient.post()
                    .uri("/analyze-image")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(MlOcrResponse.class);

            if (response == null || response.extractedText() == null) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "OCR service returned an empty response.");
            }
            return response;
        } catch (HttpStatusCodeException ex) {
            HttpStatusCode status = ex.getStatusCode();
            log.warn("OCR request failed with status {}: {}", status.value(), ex.getMessage());
            if (status.value() == 413) {
                throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Screenshot is larger than 5 MB.");
            }
            if (status.value() == 415) {
                throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Use a PNG, JPEG, or WebP screenshot.");
            }
            if (status.is4xxClientError()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Could not read text from this screenshot.");
            }
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Screenshot reading is temporarily unavailable. Paste the message text instead."
            );
        } catch (RestClientException ex) {
            log.error("Failed to call OCR endpoint: {}", ex.getMessage());
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Screenshot reading is temporarily unavailable. Paste the message text instead."
            );
        }
    }
}
