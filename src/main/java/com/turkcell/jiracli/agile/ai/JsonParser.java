package com.turkcell.jiracli.agile.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Robust JSON extractor for LLM responses. Handles:
 *  - clean JSON (the OpenAI json_object normal case)
 *  - JSON wrapped in ```json fences
 *  - JSON with leading/trailing prose
 *
 * Throws {@link InvalidLlmResponseException} when no JSON can be recovered.
 */
@Component
public class JsonParser {

    private static final Logger log = LoggerFactory.getLogger(JsonParser.class);

    private static final Pattern FENCE = Pattern.compile(
            "```(?:json)?\\s*(\\{.*?\\}|\\[.*?\\])\\s*```", Pattern.DOTALL);

    private final ObjectMapper mapper;

    public JsonParser(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public JsonNode parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidLlmResponseException("Empty LLM response");
        }
        String trimmed = raw.trim();

        // 1) Direct attempt
        try {
            return mapper.readTree(trimmed);
        } catch (Exception ignore) {
            // fall through
        }

        // 2) Extract from ``` fence
        Matcher m = FENCE.matcher(trimmed);
        if (m.find()) {
            try {
                return mapper.readTree(m.group(1));
            } catch (Exception ignore) {
                // fall through
            }
        }

        // 3) Find first { ... } balanced block
        String balanced = firstBalancedObject(trimmed);
        if (balanced != null) {
            try {
                return mapper.readTree(balanced);
            } catch (Exception ignore) {
                // fall through
            }
        }

        log.warn("Could not parse JSON from LLM output (first 200 chars): {}",
                trimmed.length() > 200 ? trimmed.substring(0, 200) + "..." : trimmed);
        throw new InvalidLlmResponseException("LLM output is not valid JSON");
    }

    public <T> T parseAs(String raw, Class<T> type) {
        JsonNode node = parse(raw);
        try {
            return mapper.treeToValue(node, type);
        } catch (Exception e) {
            throw new InvalidLlmResponseException("LLM JSON does not match " + type.getSimpleName() + ": " + e.getMessage(), e);
        }
    }

    public ObjectMapper mapper() {
        return mapper;
    }

    private static String firstBalancedObject(String s) {
        int depth = 0;
        int start = -1;
        boolean inStr = false;
        boolean esc = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (esc) { esc = false; continue; }
            if (c == '\\' && inStr) { esc = true; continue; }
            if (c == '"') { inStr = !inStr; continue; }
            if (inStr) continue;
            if (c == '{') {
                if (depth == 0) start = i;
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0 && start >= 0) {
                    return s.substring(start, i + 1);
                }
            }
        }
        return null;
    }

    public static class InvalidLlmResponseException extends RuntimeException {
        public InvalidLlmResponseException(String message) { super(message); }
        public InvalidLlmResponseException(String message, Throwable cause) { super(message, cause); }
    }
}
