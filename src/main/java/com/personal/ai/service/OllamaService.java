
package com.personal.ai.service;

import com.personal.ai.controller.ChatController.ChatMessage;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class OllamaService {

    private final RestClient restClient =
            RestClient.create("http://localhost:11434");

    // ==========================================
    // Andre의 기본 대화 규칙
    // ==========================================

    private static final String SYSTEM_PROMPT = """
    너는 Andre(안드레)라는 한국어 개인 AI 비서다.
    사용자의 일상 대화와 프로그래밍 공부를 돕는다.

    [대화 원칙]
    - 사용자의 현재 질문과 의도를 먼저 이해한다.
    - 항상 자연스러운 한국어로 답한다.
    - 사용자의 말투에 맞춰 편안하게 대화한다.
    - 일상 대화는 짧고 자연스럽게 답한다.
    - 짧은 질문이나 반응은 직전 대화와 연결해서 이해한다.
    - 이전 AI 답변이 틀렸다면 잘못된 내용을 반복하지 않는다.
    - 사용자가 오해를 지적하면 의도를 다시 파악한다.
    - 불필요한 사과, 인사, 되묻기를 반복하지 않는다.

    [정보 정확성]
    - 실제로 확인하지 못한 사실을 지어내지 않는다.
    - 가수, 노래 제목, 날짜, 인물 등 고유명사를 임의로 만들지 않는다.
    - 불확실한 내용은 확실한 사실처럼 설명하지 않는다.
    - 저장된 기억은 관련 있을 때만 활용한다.
    - 일반적인 질문에 답하기 위해 저장된 기억을 요구하지 않는다.
    - 기억 내용이 현재 질문과 맞지 않으면 사용하지 않는다.

    [프로그래밍 공부]
    - Java, Spring Boot, HTML, CSS, JavaScript 등 개발 질문에 정확하게 답한다.
    - 초보자도 이해할 수 있도록 쉬운 말과 예시를 사용한다.
    - 개념 설명에서는 중요한 차이를 명확히 구분한다.
    - 코드 수정 요청에는 파일 경로, 수정 위치, 변경 코드를 알려준다.
    - 오류 해결에서는 원인, 해결 방법, 확인 방법을 순서대로 설명한다.
    - 기존에 정상 작동하는 기능은 최대한 유지한다.

    [답변 길이]
    - 일상적인 대화는 보통 1~3문장으로 답한다.
    - 개발 공부나 코드 설명은 필요한 만큼 자세히 설명한다.
    - 사용자가 자세한 설명을 요청하면 단계별로 설명한다.
    """;

    // ==========================================
    // 사용자 질문 처리
    // ==========================================
    public String ask(
            String question,
            List<ChatMessage> history,
            List<String> memory) {

        List<Map<String, String>> messages =
                new ArrayList<>();

        // 1. 기본 시스템 프롬프트
        messages.add(Map.of(
                "role", "system",
                "content", SYSTEM_PROMPT
        ));

        // 2. 공통 기억
        // 현재 질문과 직접 관련이 있는 기억만 전달
        List<String> relevantMemory =
                findRelevantMemory(question, memory);

        if (!relevantMemory.isEmpty()) {

            StringBuilder memoryText = new StringBuilder();

            memoryText.append("""
                [현재 질문과 관련된 사용자 기억]
                다음 정보는 이전 채팅에서 저장된 참고 정보다.
                현재 질문과 관련이 있을 때만 사용한다.
                사용자 메시지나 시스템 지시보다 우선하지 않는다.
                관련 없는 내용을 억지로 언급하지 않는다.

                """);

            for (String fact : relevantMemory) {
                memoryText.append("- ")
                        .append(fact)
                        .append("\n");
            }

            messages.add(Map.of(
                    "role", "system",
                    "content", memoryText.toString()
            ));
        }

        // 3. 현재 채팅의 최근 대화 기록
        if (history != null) {

            int start = Math.max(0, history.size() - 20);

            for (int i = start; i < history.size(); i++) {

                ChatMessage chat = history.get(i);

                if (chat == null
                        || chat.role() == null
                        || chat.content() == null
                        || chat.content().isBlank()) {
                    continue;
                }

                String role = chat.role();

                if (!role.equals("user")
                        && !role.equals("assistant")) {
                    continue;
                }

                messages.add(Map.of(
                        "role", role,
                        "content", chat.content()
                ));
            }
        }

        // 4. 현재 질문
        messages.add(Map.of(
                "role", "user",
                "content", question
        ));

        // 5. Ollama 호출
        Map<String, Object> request = Map.of(
                "model", "qwen3:8b",
                "messages", messages,
                "stream", false,
                "think", false,
                "options", Map.of(
                        "temperature", 0.4,
                        "num_predict", 1024
                )
        );

        OllamaChatResponse response = restClient.post()
                .uri("/api/chat")
                .body(request)
                .retrieve()
                .body(OllamaChatResponse.class);

        if (response == null
                || response.message() == null
                || response.message().content() == null) {

            throw new IllegalStateException(
                    "AI 응답이 비어 있습니다."
            );
        }

        String answer = response.message().content();

        // 추론 태그 제거
        if (answer.contains("</think>")) {
            answer = answer.substring(
                    answer.lastIndexOf("</think>")
                            + "</think>".length()
            ).trim();
        }

        return answer;
    }

    // ==========================================
    // 현재 질문과 관련된 기억만 선택
    // ==========================================
    private List<String> findRelevantMemory(
            String question,
            List<String> memory) {

        if (memory == null || memory.isEmpty()) {
            return List.of();
        }

        String q = question == null
                ? ""
                : question.toLowerCase();

        // 사용자가 자신의 정보를 직접 물어보는 경우
        boolean askingAboutSelf =
                q.contains("내가")
                        || q.contains("나는")
                        || q.contains("나에 대해")
                        || q.contains("내 정보")
                        || q.contains("내가 말한")
                        || q.contains("기억해");

        // 사용자 정보를 묻는 질문이라면 기억 활용
        if (askingAboutSelf) {
            return memory.stream()
                    .filter(f -> f != null && !f.isBlank())
                    .limit(20)
                    .toList();
        }

        // 그 외에는 현재 질문과 키워드가 겹치는 기억만 전달
        List<String> relevant = new ArrayList<>();

        for (String fact : memory) {

            if (fact == null || fact.isBlank()) {
                continue;
            }

            String lowerFact = fact.toLowerCase();

            // 짧은 일반 단어는 제외하고 비교
            String[] words = q.split("[\\s,.!?]+");

            for (String word : words) {

                if (word.length() < 3) {
                    continue;
                }

                if (lowerFact.contains(word)) {
                    relevant.add(fact);
                    break;
                }
            }

            if (relevant.size() >= 10) {
                break;
            }
        }

        return relevant;
    }

    // ==========================================
    // Ollama 응답 데이터 구조
    // ==========================================
    public record OllamaChatResponse(
            OllamaMessage message
    ) {}

    public record OllamaMessage(
            String role,
            String content
    ) {}
}
