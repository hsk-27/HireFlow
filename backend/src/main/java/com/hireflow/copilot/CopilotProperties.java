package com.hireflow.copilot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Runtime configuration for external LLM reasoning providers with safe offline defaults.
 */
@Component
public class CopilotProperties {

    private final String provider;
    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final int timeoutMs;

    public CopilotProperties(
            @Value("${hireflow.copilot.provider:gemini}") String provider,
            @Value("${hireflow.copilot.api-key:}") String apiKey,
            @Value("${hireflow.copilot.model:gemini-2.5-flash}") String model,
            @Value("${hireflow.copilot.base-url:}") String baseUrl,
            @Value("${hireflow.copilot.timeout-ms:12000}") int timeoutMs
    ) {
        this.provider = provider != null ? provider.trim().toLowerCase() : "deterministic";
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = model != null && !model.isBlank() ? model.trim() : "gemini-2.5-flash";
        this.baseUrl = baseUrl != null ? baseUrl.trim() : "";
        this.timeoutMs = Math.max(1000, timeoutMs);
    }

    public String getProvider() {
        return provider;
    }

    public String getApiKey() {
        return apiKey;
    }

    public String getModel() {
        return model;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }

    public boolean hasExternalCredentials() {
        return !apiKey.isBlank() && !"deterministic".equalsIgnoreCase(provider);
    }
}
