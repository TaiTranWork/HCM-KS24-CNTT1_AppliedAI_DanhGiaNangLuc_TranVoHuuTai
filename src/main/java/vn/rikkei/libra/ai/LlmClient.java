package vn.rikkei.libra.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.rikkei.libra.common.BusinessException;

@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);
    private static final long MAX_RETRY_AFTER_SECONDS = 3L;

    private final LlmProperties properties;
    private final ObjectMapper objectMapper;

    public LlmClient(LlmProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public String chatCompletion(String systemPrompt, String userPrompt) {
        int timeoutSec = properties.effectiveTimeoutSeconds();
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(timeoutSec))
                .build();

        String endpoint = normalizeBaseUrl(properties.baseUrl()) + "/chat/completions";
        String requestBody = buildRequestBody(systemPrompt, userPrompt);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Authorization", "Bearer " + (properties.apiKey() == null ? "" : properties.apiKey()))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = sendWith429Retry(client, request);
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            log.warn("LLM trả mã HTTP {}", status);
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
                    "Dịch vụ AI tạm thời không khả dụng");
        }

        return extractContent(response.body());
    }

    private HttpResponse<String> sendWith429Retry(HttpClient client, HttpRequest request) {
        HttpResponse<String> response = execute(client, request);
        if (response.statusCode() == 429) {
            long waitSeconds = parseRetryAfterSeconds(response);
            if (waitSeconds > 0) {
                try {
                    Thread.sleep(waitSeconds * 1000L);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
                            "Dịch vụ AI tạm thời không khả dụng");
                }
            }
            response = execute(client, request);
        }
        return response;
    }

    private HttpResponse<String> execute(HttpClient client, HttpRequest request) {
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
                    "Dịch vụ AI tạm thời không khả dụng");
        } catch (IOException | IllegalArgumentException ex) {
            log.warn("Không kết nối được tới dịch vụ LLM: {}", ex.getClass().getSimpleName());
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
                    "Dịch vụ AI tạm thời không khả dụng");
        }
    }

    private long parseRetryAfterSeconds(HttpResponse<String> response) {
        return response.headers().firstValue("Retry-After")
                .map(String::trim)
                .map(val -> {
                    try {
                        long parsed = Long.parseLong(val);
                        return Math.min(MAX_RETRY_AFTER_SECONDS, Math.max(0L, parsed));
                    } catch (NumberFormatException ex) {
                        return 1L;
                    }
                })
                .orElse(1L);
    }

    private String buildRequestBody(String systemPrompt, String userPrompt) {
        Map<String, Object> payload = Map.of(
                "model", properties.model(),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                ),
                "response_format", Map.of("type", "json_object")
        );
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (IOException ex) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
                    "Không tạo được yêu cầu tới dịch vụ AI");
        }
    }

    private String extractContent(String body) {
        if (body == null || body.isBlank()) {
            throw new BadAiOutputException("Phản hồi LLM rỗng");
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw new BadAiOutputException("Thiếu choices trong phản hồi LLM");
            }
            JsonNode contentNode = choices.get(0).path("message").path("content");
            if (contentNode.isMissingNode() || contentNode.isNull() || contentNode.asText().isBlank()) {
                throw new BadAiOutputException("Thiếu message.content trong phản hồi LLM");
            }
            return contentNode.asText();
        } catch (IOException ex) {
            throw new BadAiOutputException("Không đọc được JSON phản hồi từ LLM");
        }
    }

    private String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
                    "Chưa cấu hình địa chỉ dịch vụ AI");
        }
        String trimmed = baseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    static class BadAiOutputException extends RuntimeException {
        BadAiOutputException(String message) {
            super(message);
        }
    }
}
