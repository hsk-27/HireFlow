package com.hireflow.copilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pluggable LLM gateway supporting Google Gemini structured JSON outputs and
 * OpenAI-compatible endpoints via Spring RestClient, with bounded timeouts and safe fallback.
 */
@Component
public class GenerativeReasoningClient {

    private static final Logger log = LoggerFactory.getLogger(GenerativeReasoningClient.class);

    private static final String DEFAULT_GEMINI_BASE = "https://generativelanguage.googleapis.com";
    private static final String DEFAULT_OPENAI_BASE = "https://api.openai.com";

    private final CopilotProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public GenerativeReasoningClient(CopilotProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(properties.getTimeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(properties.getTimeoutMs()));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    public boolean isExternalEnabled() {
        return properties.hasExternalCredentials();
    }

    public Optional<StructuredEvaluationOutput> synthesizeEvaluation(String systemPrompt, String groundedUserContext) {
        if (!isExternalEnabled()) {
            return Optional.empty();
        }
        try {
            String rawJson = invokeConfiguredProvider(systemPrompt, groundedUserContext);
            if (rawJson == null || rawJson.isBlank()) {
                return Optional.empty();
            }
            JsonNode root = objectMapper.readTree(stripJsonFences(rawJson));
            int fitScore = root.path("fitScore").asInt(50);
            double confidence = root.path("confidenceScore").asDouble(0.75);
            String advisory = root.path("advisoryRecommendation").asText("UNDER_REVIEW");
            String summary = root.path("executiveSummary").asText("");
            if (summary.isBlank()) {
                return Optional.empty();
            }

            List<String> strengths = readStringList(root.path("matchedStrengths"));
            List<String> gaps = readStringList(root.path("identifiedGaps"));
            List<InterviewProbeQuestion> questions = readQuestions(root.path("interviewQuestions"));

            ExecutionMode mode = "openai".equalsIgnoreCase(properties.getProvider())
                    ? ExecutionMode.OPENAI_COMPATIBLE
                    : ExecutionMode.GEMINI_REST;

            return Optional.of(new StructuredEvaluationOutput(
                    fitScore, confidence, advisory, summary,
                    strengths, gaps, questions, mode, properties.getModel()
            ));
        } catch (Exception ex) {
            log.warn("External reasoning provider fallback triggered: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public Optional<DraftRequisitionResponse> draftRequisition(String systemPrompt, String seedContext, long startMs) {
        if (!isExternalEnabled()) {
            return Optional.empty();
        }
        try {
            String rawJson = invokeConfiguredProvider(systemPrompt, seedContext);
            if (rawJson == null || rawJson.isBlank()) {
                return Optional.empty();
            }
            JsonNode root = objectMapper.readTree(stripJsonFences(rawJson));
            String description = root.path("description").asText("");
            if (description.isBlank()) {
                return Optional.empty();
            }
            String responsibilities = root.path("responsibilities").asText("");
            String qualifications = root.path("requiredQualifications").asText("");
            int expMin = Math.max(0, Math.min(20, root.path("recommendedExperienceMin").asInt(2)));
            double cgpa = Math.max(0.0, Math.min(10.0, root.path("recommendedMinCgpa").asDouble(7.0)));
            List<String> skills = readStringList(root.path("suggestedSkills"));

            ExecutionMode mode = "openai".equalsIgnoreCase(properties.getProvider())
                    ? ExecutionMode.OPENAI_COMPATIBLE
                    : ExecutionMode.GEMINI_REST;

            return Optional.of(new DraftRequisitionResponse(
                    description,
                    responsibilities,
                    qualifications,
                    expMin,
                    java.math.BigDecimal.valueOf(cgpa).setScale(2, java.math.RoundingMode.HALF_UP),
                    skills,
                    mode,
                    properties.getModel(),
                    System.currentTimeMillis() - startMs
            ));
        } catch (Exception ex) {
            log.warn("External requisition drafting fallback triggered: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private String invokeConfiguredProvider(String systemPrompt, String userContext) {
        if ("openai".equalsIgnoreCase(properties.getProvider())) {
            return callOpenAiCompatible(systemPrompt, userContext);
        }
        return callGeminiRest(systemPrompt, userContext);
    }

    private String callGeminiRest(String systemPrompt, String userContext) {
        String base = properties.getBaseUrl().isBlank() ? DEFAULT_GEMINI_BASE : properties.getBaseUrl();
        String uri = String.format("%s/v1beta/models/%s:generateContent?key=%s",
                base, properties.getModel(), properties.getApiKey());

        Map<String, Object> payload = Map.of(
                "systemInstruction", Map.of(
                        "parts", List.of(Map.of("text", systemPrompt))
                ),
                "contents", List.of(Map.of(
                        "role", "user",
                        "parts", List.of(Map.of("text", userContext))
                )),
                "generationConfig", Map.of(
                        "temperature", 0.2,
                        "responseMimeType", "application/json"
                )
        );

        String responseBody = restClient.post()
                .uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class);

        try {
            JsonNode root = objectMapper.readTree(responseBody);
            return root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText(null);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to extract Gemini response text", ex);
        }
    }

    private String callOpenAiCompatible(String systemPrompt, String userContext) {
        String base = properties.getBaseUrl().isBlank() ? DEFAULT_OPENAI_BASE : properties.getBaseUrl();
        String uri = base + "/v1/chat/completions";

        Map<String, Object> payload = Map.of(
                "model", properties.getModel(),
                "temperature", 0.2,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userContext)
                )
        );

        String responseBody = restClient.post()
                .uri(uri)
                .header("Authorization", "Bearer " + properties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class);

        try {
            JsonNode root = objectMapper.readTree(responseBody);
            return root.path("choices").path(0).path("message").path("content").asText(null);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to extract OpenAI-compatible message content", ex);
        }
    }

    private String stripJsonFences(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("```json")) {
            trimmed = trimmed.substring(7);
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.substring(3);
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.trim();
    }

    private List<String> readStringList(JsonNode arrayNode) {
        if (!arrayNode.isArray()) {
            return List.of();
        }
        return objectMapper.convertValue(arrayNode,
                objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
    }

    private List<InterviewProbeQuestion> readQuestions(JsonNode arrayNode) {
        if (!arrayNode.isArray()) {
            return List.of();
        }
        return objectMapper.convertValue(arrayNode,
                objectMapper.getTypeFactory().constructCollectionType(List.class, InterviewProbeQuestion.class));
    }
}
