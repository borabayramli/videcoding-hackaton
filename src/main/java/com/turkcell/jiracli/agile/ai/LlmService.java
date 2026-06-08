package com.turkcell.jiracli.agile.ai;

/**
 * Provider-agnostic LLM completion API.
 * Implementations: OpenAiClient (real LLM), StubClient (offline canned responses).
 * Selected via `llm.provider` property.
 */
public interface LlmService {

    /**
     * Sends the prompt to the LLM and returns the raw text content.
     * For JSON-mode prompts (default) the content is expected to be a JSON object string.
     */
    String complete(String prompt);

    /** Identifies which provider answered (used for telemetry / fallback decisions). */
    String providerName();
}
