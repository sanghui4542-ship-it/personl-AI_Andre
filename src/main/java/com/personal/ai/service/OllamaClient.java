package com.personal.ai.service;

import java.time.Duration;
import java.net.SocketTimeoutException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OllamaClient {
    private final RestClient client;
    private final RestClient healthClient;
    private final String chatModel;
    private final String memoryModel;
    private final JsonMapper mapper = JsonMapper.builder().build();

    public OllamaClient(@Value("${andre.ollama.url}") String url,
                        @Value("${andre.ollama.chat-model}") String chatModel,
                        @Value("${andre.ollama.memory-model}") String memoryModel,
                        @Value("${andre.ollama.timeout}") Duration timeout) {
        this.client = createClient(url, timeout);
        this.healthClient = createClient(url, Duration.ofSeconds(5));
        this.chatModel = chatModel;
        this.memoryModel = memoryModel;
    }

    private static RestClient createClient(String url, Duration timeout) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(timeout);
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    String chat(List<Map<String, String>> messages, Map<String, Object> options) {
        return ask(chatModel, messages, options, false);
    }

    String memory(List<Map<String, String>> messages, Map<String, Object> options) {
        return ask(memoryModel, messages, options, true);
    }

    void streamChat(List<Map<String, String>> messages, Map<String, Object> options, Consumer<String> output) {
        try {
            client.post().uri("/api/chat").body(Map.of(
                    "model", chatModel, "messages", messages, "stream", true, "think", false,
                    "options", options, "keep_alive", "15m"))
                    .exchange((request, response) -> {
                        if (response.getStatusCode().value() == 404) {
                            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                                    "Ollama 모델을 찾을 수 없습니다. (" + chatModel + ")");
                        }
                        if (response.getStatusCode().isError()) {
                            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                                    "Ollama에서 요청을 처리하지 못했습니다.");
                        }
                        try (var reader = new BufferedReader(new InputStreamReader(response.getBody(), StandardCharsets.UTF_8))) {
                            var prefix = new StringBuilder();
                            boolean started = false;
                            boolean done = false;
                            String line;
                            while ((line = reader.readLine()) != null) {
                                if (line.isBlank()) continue;
                                var chunk = mapper.readTree(line);
                                if (chunk.hasNonNull("error")) break;
                                String text = chunk.path("message").path("content").asText("");
                                if (!text.isEmpty()) {
                                    if (started) {
                                        output.accept(text);
                                    } else {
                                        prefix.append(text);
                                        String candidate = prefix.toString().stripLeading();
                                        if (candidate.startsWith("<think>")) {
                                            int end = candidate.indexOf("</think>");
                                            if (end < 0) continue;
                                            candidate = candidate.substring(end + 8).stripLeading();
                                            prefix.setLength(0);
                                            prefix.append(candidate);
                                        }
                                        if (!candidate.isEmpty() && !"<think>".startsWith(candidate)) {
                                            output.accept(candidate);
                                            started = true;
                                        }
                                    }
                                }
                                if (chunk.path("done").asBoolean(false)) {
                                    done = true;
                                    break;
                                }
                            }
                            if (!done || !started) {
                                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                                        "AI 답변을 끝까지 받지 못했습니다.");
                            }
                        }
                        return null;
                    });
        } catch (ResourceAccessException e) {
            throw connectionError(e);
        } catch (RestClientException | tools.jackson.core.JacksonException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Ollama 응답을 읽지 못했습니다.", e);
        }
    }

    private String ask(String model, List<Map<String, String>> messages, Map<String, Object> options,
                       boolean requireCompleteResponse) {
        try {
            Map<String, Object> request = new HashMap<>(Map.of(
                    "model", model, "messages", messages, "stream", false, "think", false, "options", options));
            if (!requireCompleteResponse) {
                request.put("keep_alive", "15m");
            }
            ChatResponse response = client.post().uri("/api/chat")
                    .body(request)
                    .retrieve().body(ChatResponse.class);
            if (requireCompleteResponse && response != null && "length".equals(response.done_reason())) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "기억 모델 응답이 길이 제한으로 중단되었습니다.");
            }
            String answer = response == null || response.message() == null ? null : response.message().content();
            if (answer != null) {
                int end = answer.lastIndexOf("</think>");
                answer = end >= 0 ? answer.substring(end + "</think>".length()).strip() : answer.strip();
                if (!answer.isBlank() && !answer.startsWith("<think>")) {
                    return answer;
                }
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI에서 유효한 응답을 받지 못했습니다.");
        } catch (ResourceAccessException e) {
            throw connectionError(e);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Ollama 모델을 찾을 수 없습니다. (" + model + ")", e);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Ollama에서 요청을 처리하지 못했습니다.", e);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Ollama 응답을 읽지 못했습니다.", e);
        }
    }

    private ResponseStatusException connectionError(ResourceAccessException e) {
        if (e.getMostSpecificCause() instanceof SocketTimeoutException) {
            return new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "Ollama 응답 시간이 초과되었습니다.", e);
        }
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Ollama에 연결할 수 없습니다.", e);
    }

    public ConnectionStatus checkConnection() {
        try {
            Tags tags = healthClient.get().uri("/api/tags").retrieve().body(Tags.class);
            if (tags == null || tags.models() == null) {
                return new ConnectionStatus(false, false, false);
            }
            return new ConnectionStatus(true, hasModel(tags, chatModel), hasModel(tags, memoryModel));
        } catch (RestClientException e) {
            return new ConnectionStatus(false, false, false);
        }
    }

    private boolean hasModel(Tags tags, String model) {
        String tag = model.substring(model.lastIndexOf('/') + 1).contains(":") ? model : model + ":latest";
        return tags.models().stream().anyMatch(item -> item != null && tag.equals(item.name()));
    }

    public record ConnectionStatus(boolean ollamaReachable, boolean chatModelAvailable, boolean memoryModelAvailable) {}
    public record ChatResponse(ChatMessage message, String done_reason) {}
    public record ChatMessage(String content) {}
    public record Tags(List<Model> models) {}
    public record Model(String name) {}
}
