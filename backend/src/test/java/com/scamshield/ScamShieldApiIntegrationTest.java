package com.scamshield;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scamshield.ml.MlClient;
import com.scamshield.ml.MlDtos.MlAnalyzeResponse;
import com.scamshield.ml.MlDtos.MlLinkFinding;
import com.scamshield.ml.MlDtos.MlRiskyPhrase;
import com.scamshield.scan.ScanRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ScamShieldApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ScanRepository scanRepository;

    @MockitoBean
    private MlClient mlClient;

    @BeforeEach
    void setupMlMock() {
        when(mlClient.analyzeText(anyString(), anyString())).thenReturn(new MlAnalyzeResponse(
                "LIKELY_SCAM",
                88,
                0.79,
                92,
                "KYC_PHISHING",
                "en",
                List.of(new MlRiskyPhrase("KYC expired", "KYC_THREAT", "Banks do not ask for KYC via SMS links.")),
                List.of("Threatens account suspension."),
                List.of("Call 1930 or report at https://cybercrime.gov.in."),
                List.of(new MlLinkFinding("http://bit.ly/demo", List.of("URL_SHORTENER"), "HIGH")),
                "tfidf-lr-v1"
        ));
    }

    private String registerAndGetToken(String name, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", name,
                                "email", email,
                                "password", "StrongPass@123"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    @Test
    void fullFlowEnforcesAuthPiiMaskingOwnershipFeedbackDashboardAndDelete() throws Exception {
        // 1. Public health endpoint works; protected endpoint rejects missing JWT
        mockMvc.perform(get("/api/v1/health")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/scans")).andExpect(status().isUnauthorized());

        // 2. Register User A and User B; duplicate email returns 409
        String unique = UUID.randomUUID().toString().substring(0, 8);
        String emailA = "alice-" + unique + "@example.com";
        String tokenA = registerAndGetToken("Alice", emailA);
        String tokenB = registerAndGetToken("Bob", "bob-" + unique + "@example.com");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Alice Dup",
                                "email", emailA,
                                "password", "StrongPass@123"
                        ))))
                .andExpect(status().isConflict());

        // 3. Create scan with raw phone, UPI ID, and bank account -> MUST be masked before DB/response
        MvcResult scanRes = mockMvc.perform(post("/api/v1/scans")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "message", "URGENT KYC expired! Call 9876543210, pay scam@okaxis or A/c 1234567890123 http://bit.ly/demo",
                                "language", "en"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verdict").value("LIKELY_SCAM"))
                .andExpect(jsonPath("$.piiMaskedCount").value(3))
                .andExpect(jsonPath("$.aiProvider").value("NONE"))
                .andExpect(jsonPath("$.disclaimer").isNotEmpty())
                .andReturn();

        JsonNode scanJson = objectMapper.readTree(scanRes.getResponse().getContentAsString());
        String scanId = scanJson.get("id").asText();
        String storedMasked = scanJson.get("maskedText").asText();
        assertThat(storedMasked)
                .doesNotContain("9876543210")
                .doesNotContain("scam@okaxis")
                .doesNotContain("1234567890123")
                .contains("[PHONE]", "[UPI_ID]", "[ACCOUNT]");

        assertThat(scanRepository.findById(UUID.fromString(scanId)).orElseThrow().getMaskedText())
                .isEqualTo(storedMasked);

        // 4. User B cannot view or delete User A's scan (404 avoids leaking existence)
        mockMvc.perform(get("/api/v1/scans/" + scanId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/scans/" + scanId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // 5. Feedback works once, duplicate returns 409
        mockMvc.perform(post("/api/v1/scans/" + scanId + "/feedback")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reportedVerdict", "SAFE",
                                "comment", "Testing feedback flow."
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"));

        mockMvc.perform(post("/api/v1/scans/" + scanId + "/feedback")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reportedVerdict", "SAFE",
                                "comment", "Duplicate attempt."
                        ))))
                .andExpect(status().isConflict());

        // 6. Dashboard reflects User A's scan (1) and keeps User B isolated (0)
        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalScans").value(1))
                .andExpect(jsonPath("$.byScamType[0].scamType").value("KYC_PHISHING"));

        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalScans").value(0));

        // 7. Admin endpoint is forbidden for regular USER
        mockMvc.perform(get("/api/v1/admin/feedback")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());

        // 8. Owner can delete scan
        mockMvc.perform(delete("/api/v1/scans/" + scanId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/scans/" + scanId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());
    }
}
