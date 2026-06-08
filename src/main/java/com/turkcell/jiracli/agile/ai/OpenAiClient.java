package com.turkcell.jiracli.agile.ai;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * OpenAI Chat Completions client. Uses JSON mode (response_format=json_object)
 * so the model returns a parseable JSON object string.
 *
 * Active when {@code llm.provider=openai} (default). Requires {@code OPENAI_API_KEY}.
 */
@Component
@ConditionalOnProperty(name = "llm.provider", havingValue = "openai", matchIfMissing = true)
public class OpenAiClient implements LlmService {

    private static final Logger log = LoggerFactory.getLogger(OpenAiClient.class);

    private final RestClient http;
    private final String apiKey;
    private final String model;
    private final double temperature;

    public OpenAiClient(
            @Value("${llm.api-key:}") String apiKey,
            @Value("${llm.model:gpt-4o-mini}") String model,
            @Value("${llm.base-url:https://api.openai.com/v1}") String baseUrl,
            @Value("${llm.temperature:0.2}") double temperature,
            @Value("${llm.organization:}") String organization) {
        this.apiKey = apiKey;
        this.model = model;
        this.temperature = temperature;
        var builder = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        if (organization != null && !organization.isBlank()) {
            builder.defaultHeader("OpenAI-Organization", organization);
        }
        this.http = builder.build();
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("OpenAI client created with EMPTY api-key. Set OPENAI_API_KEY env var.");
        }
    }

    @Override
    public String complete(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "OPENAI_API_KEY missing — set env var or switch LLM_PROVIDER=stub.");
        }
        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "response_format", Map.of("type", "json_object"),
                "temperature", temperature);

        JsonNode resp = http.post()
                .uri("/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        if (resp == null) {
            throw new IllegalStateException("OpenAI returned empty body.");
        }
        JsonNode contentNode = resp.at("/choices/0/message/content");
        if (contentNode.isMissingNode() || contentNode.isNull()) {
            throw new IllegalStateException("OpenAI response missing choices[0].message.content: " + resp);
        }
        return contentNode.asText();
    }

    @Override
    public String providerName() {
        return "openai:" + model;
    }
}
