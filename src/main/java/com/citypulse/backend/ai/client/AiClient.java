package com.citypulse.backend.ai.client;

import com.citypulse.backend.ai.dto.AiAnalysisResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * HTTP client for communicating with the CityPulse AI service.
 * Isolated behind this class so the rest of the application does not
 * directly call the FastAPI service.
 */
@Component
public class AiClient {

    private static final Logger log = LoggerFactory.getLogger(AiClient.class);

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final ObjectMapper objectMapper;

    public AiClient(@Value("${citypulse.ai.base-url}") String baseUrl,
                    @Value("${citypulse.ai.connect-timeout}") Duration connectTimeout,
                    @Value("${citypulse.ai.read-timeout}") Duration readTimeout,
                    ObjectMapper objectMapper) {
        this.baseUrl = baseUrl;
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.restTemplate = new RestTemplate(factory);
    }

    /**
     * Send an image to the AI service for analysis.
     * @param imageBytes the image binary data
     * @param filename the original filename
     * @return the AI analysis response
     * @throws RestClientException on connection or HTTP errors
     * @throws ResourceAccessException on timeout
     */
    public AiAnalysisResponse analyze(byte[] imageBytes, String filename) {
        ByteArrayResource resource = new ByteArrayResource(imageBytes) {
            @Override
            public String getFilename() {
                return filename;
            }
        };

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", resource);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

        log.info("Sending image '{}' ({} bytes) to AI service at {}/analyze", filename, imageBytes.length, baseUrl);

        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/analyze",
                HttpMethod.POST,
                requestEntity,
                String.class
        );

        try {
            AiAnalysisResponse parsed = objectMapper.readValue(response.getBody(), AiAnalysisResponse.class);
            log.info("AI response: category={}, confidence={}, severity={}",
                    parsed.getCategory(), parsed.getConfidence(), parsed.getSeverity());
            return parsed;
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse AI response: " + e.getMessage(), e);
        }
    }

    /**
     * Check AI service health.
     * @return true if healthy
     */
    public boolean isHealthy() {
        try {
            ResponseEntity<String> response = restTemplate.getForEntity(baseUrl + "/health", String.class);
            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.warn("AI health check failed: {}", e.getMessage());
            return false;
        }
    }
}
