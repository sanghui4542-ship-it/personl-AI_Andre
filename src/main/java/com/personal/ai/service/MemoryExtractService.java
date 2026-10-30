
package com.personal.ai.service;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class MemoryExtractService {

    private final RestClient restClient =
            RestClient.create("http://localhost:11434");

    // ========================================
    // 1. 사용자 대화에서 기억 추출
    // ========================================
    public List<String> extract(
            String userMessage,
            List<String> existing) {

        if (userMessage == null || userMessage.isBlank()) {
            return List.of();
        }

        String prompt = """
            사용자 메시지에서 장기간 유용할 수 있는
            사용자 본인에 관한 사실만 추출한다.

            [규칙]
            - 사용자가 직접 말한 사실만 추출한다.
            - 단순 질문, 가정, 인용은 제외한다.
            - 다른 사람에 관한 사실은 제외한다.
            - 추측해서 새로운 정보를 만들지 않는다.
            - 이미 저장된 기억과 중복되는 내용은 제외한다.
            - 비밀번호, 토큰, 연락처, 상세 주소,
              건강 등 민감한 정보는 제외한다.

            추출할 내용이 없으면 NONE만 출력한다.

            기억할 내용이 있다면 최대 3줄로 출력한다.
            각 줄은 FACT: 로 시작한다.

            예시:
            FACT: 사용자는 Java를 공부하고 있다.
            FACT: 사용자는 Spring Boot를 배우고 있다.

            다른 설명이나 마크다운은 출력하지 않는다.
            """;

        String content =
                "기존 기억:\n" +
                        String.join("\n",
                                existing == null ? List.of() : existing) +
                        "\n\n새 사용자 메시지:\n" +
                        userMessage;

        return callModel(prompt, content, 3);
    }

    // ========================================
    // 2. 중복 기억 통합
    // ========================================
    public List<String> organize(List<String> existing) {

        if (existing == null) {
            return List.of();
        }

        if (existing.size() < 2) {
            return existing;
        }

        if (existing.size() > 35) {
            throw new IllegalArgumentException(
                    "기억은 최대 35개까지 한 번에 정리할 수 있습니다."
            );
        }

        String prompt = """
            너는 개인 AI 비서의 장기 기억을
            정리하는 도우미다.

            [기억 정리 규칙]
            - 제공된 기억에 있는 정보만 사용한다.
            - 의미가 겹치는 사실은 하나로 합친다.
            - 서로 다른 사실은 모두 보존한다.
            - 새로운 사실을 만들지 않는다.
            - 서로 충돌하는 정보는 임의로 결정하지 않는다.
            - 확실하지 않은 정보는 각각 보존한다.
            - 비밀번호, 토큰, 전화번호, 상세 주소,
              건강 등 민감한 내용은 출력하지 않는다.

            출력 형식:
            FACT: 정리된 기억

            한 줄에 하나씩 출력한다.
            다른 설명이나 번호, 마크다운은 작성하지 않는다.
            """;

        String content =
                "정리할 기존 기억:\n" +
                        String.join("\n", existing);

        return callModel(prompt, content, 35);
    }

    // ========================================
    // 3. Ollama 호출 공통 처리
    // ========================================
    private List<String> callModel(
            String prompt,
            String content,
            int maxFacts) {

        Map<String, Object> request = Map.of(
                "model", "qwen3.5:4b",
                "messages", List.of(
                        Map.of(
                                "role", "system",
                                "content", prompt
                        ),
                        Map.of(
                                "role", "user",
                                "content", content
                        )
                ),
                "stream", false,
                "think", false,
                "options", Map.of(
                        "temperature", 0.0,
                        "num_predict",
                        maxFacts > 3 ? 1500 : 180
                )
        );

        try {
            ExtractResponse response = restClient.post()
                    .uri("/api/chat")
                    .body(request)
                    .retrieve()
                    .body(ExtractResponse.class);

            if (response == null
                    || response.message() == null
                    || response.message().content() == null) {
                return List.of();
            }

            String raw = response.message().content();

            if (raw.contains("</think>")) {
                raw = raw.substring(
                        raw.lastIndexOf("</think>")
                                + "</think>".length()
                );
            }

            List<String> facts = new ArrayList<>();

            for (String line : raw.split("\\R")) {

                line = line.trim();

                if (!line.startsWith("FACT:")) {
                    continue;
                }

                String fact =
                        line.substring(5).trim();

                if (fact.isBlank()
                        || fact.length() > 180
                        || facts.contains(fact)) {
                    continue;
                }

                facts.add(fact);

                if (facts.size() >= maxFacts) {
                    break;
                }
            }

            return facts;

        } catch (Exception e) {
            System.err.println(
                    "[Andre Memory] 분석 실패: "
                            + e.getMessage()
            );
            return List.of();
        }
    }

    public record ExtractResponse(
            ExtractMessage message
    ) {}

    public record ExtractMessage(
            String role,
            String content
    ) {}
}
