
package com.personal.ai.controller;

import com.personal.ai.service.OllamaService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final OllamaService ollamaService;

    public ChatController(OllamaService ollamaService) {
        this.ollamaService = ollamaService;
    }

    @PostMapping
    public Map<String, String> chat(
            @RequestBody ChatRequest request) {

        String question = request.message();

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException(
                    "질문을 입력해 주세요."
            );
        }

        String answer = ollamaService.ask(
                question,
                request.history(),
                request.memory()
        );

        return Map.of("answer", answer);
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
