
package com.personal.ai.controller;

import com.personal.ai.service.OllamaService;
import com.personal.ai.service.OllamaClient;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final OllamaService ollamaService;
    private final OllamaClient ollamaClient;
    private final JsonMapper mapper = JsonMapper.builder().build();

    public ChatController(OllamaService ollamaService, OllamaClient ollamaClient) {
        this.ollamaService = ollamaService;
        this.ollamaClient = ollamaClient;
    }

    @GetMapping("/status")
    public OllamaClient.ConnectionStatus status() {
        return ollamaClient.checkConnection();
    }

    @PostMapping
    public Map<String, String> chat(
            @RequestBody ChatRequest request) {
        String answer = ollamaService.ask(requireQuestion(request), request.history(), request.memory());
        return Map.of("answer", answer);
    }

    @PostMapping(value = "/stream", produces = "application/x-ndjson")
    public StreamingResponseBody stream(@RequestBody ChatRequest request) {
        String question = requireQuestion(request);
        return output -> {
            try {
                ollamaService.stream(question, request.history(), request.memory(),
                        text -> writeEvent(output, Map.of("text", text)));
                writeEvent(output, Map.of("done", true));
            } catch (ResponseStatusException error) {
                writeEvent(output, Map.of("error", error.getReason()));
            } catch (UncheckedIOException error) {
                throw error.getCause();
            }
        };
    }

    private void writeEvent(OutputStream output, Map<String, ?> event) {
        try {
            output.write(mapper.writeValueAsBytes(event));
            output.write('\n');
            output.flush();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private String requireQuestion(ChatRequest request) {
        if (request.message() == null || request.message().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "질문을 입력해 주세요.");
        }
        return request.message();
    }

    public record ChatRequest(
            String message,
            List<ChatMessage> history,
            List<String> memory
    ) {}

    public record ChatMessage(
            String role,
            String content
    ) {}
}
