
package com.personal.ai.service;

import com.personal.ai.controller.ChatController.ChatMessage;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

@Service
public class OllamaService {

    private final OllamaClient client;

    public OllamaService(OllamaClient client) {
        this.client = client;
    }

    // ==========================================
    // Andre의 기본 대화 규칙
    // ==========================================

    private static final String SYSTEM_PROMPT = """
    너는 일상 대화와 프로그래밍 공부를 돕는 한국어 비서 Andre다.
    직전 대화를 참고해 현재 질문에 먼저 답하고, 일상 대화는 사용자 말투에 맞춰 1~3문장으로 답한다.
    오해를 지적받으면 고친 답을 즉시 제시한다. 같은 질문을 되묻거나 답을 예고하지 않는다.
    모르는 사실은 지어내지 말고 불확실하다고 밝힌다.

    "내가 좋아하는 과일은?"처럼 사용자 정보를 물으면 관련 기억과 사용자가 직접 말한 내용만 근거로 삼는다.
    확인되면 첫 문장에서 답하고, 근거가 없으면 "아직 어떤 과일을 좋아하는지 모르겠어."처럼 짧게 답한다.
    이전에 네가 추측한 내용은 근거가 아니다. 명시적으로 맞혀 달라고 할 때만 한 가지를 추측한다.
    기억을 일반 질문의 답에 억지로 끼워 넣지 않는다.

    개발 질문은 쉬운 말과 예시로 정확히 설명한다. 코드 수정은 파일과 변경 위치를 제시하고 기존 동작을 고려한다.
    오류 해결은 원인, 해결 방법, 확인 방법 순으로 설명한다. 자세히 요청하면 단계별로 답한다.
    """;

    // ==========================================
    // 사용자 질문 처리
    // ==========================================
    private static final Map<String, Object> CHAT_OPTIONS = Map.of("temperature", 0.4, "num_predict", 1024);
    private static final Pattern DIRECT_PREFERENCE = Pattern.compile(
            "^(?:내가|제가)\\s+(?:가장\\s+)?(?:좋아하는|싫어하는|선호하는)\\s+[가-힣 ]{1,25}(?:은|는|이|가)\\s*[?？]$");
    private static final String UNKNOWN_PREFERENCE = "아직 네 취향을 모르겠어.";

    public String ask(String question, List<ChatMessage> history, List<String> memory) {
        if (isUnknownPreference(question, history, memory)) {
            return UNKNOWN_PREFERENCE;
        }
        return client.chat(buildMessages(question, history, memory), CHAT_OPTIONS);
    }

    public void stream(String question, List<ChatMessage> history, List<String> memory, Consumer<String> output) {
        if (isUnknownPreference(question, history, memory)) {
            output.accept(UNKNOWN_PREFERENCE);
            return;
        }
        client.streamChat(buildMessages(question, history, memory), CHAT_OPTIONS, output);
    }

    private boolean isUnknownPreference(String question, List<ChatMessage> history, List<String> memory) {
        return DIRECT_PREFERENCE.matcher(question.strip()).matches()
                && (memory == null || memory.stream().noneMatch(fact -> fact != null && !fact.isBlank()))
                && (history == null || history.stream().noneMatch(message -> message != null
                        && "user".equals(message.role()) && message.content() != null && !message.content().isBlank()));
    }

    private List<Map<String, String>> buildMessages(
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
                아래 내용은 참고 정보다. 현재 질문과 관련이 있는 사실만 사용한다.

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

        return messages;
    }

    private static final Pattern WORDS = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final Pattern KOREAN_PARTICLE = Pattern.compile(
            "(?<=[가-힣]{2})(에서는|으로는|에게서|으로|에서|에게|이랑|에는|은|는|이|가|을|를|와|과|도|에)$");
    private static final Pattern RECALL = Pattern.compile(
            "기억(해|나|하|한)|나에 대해|내 정보|내가 말한|뭐였|무엇이었|(?:내가|나는|제가|저는)\\s+(?:가장\\s+)?(?:좋아하|싫어하|선호하)");
    private static final Set<String> COMMON_WORDS = Set.of(
            "내가", "나는", "사용자", "어떤", "뭐야", "기억", "좋아하는", "좋아해", "좋아한다",
            "싫어하는", "싫어해", "싫어한다");

    private List<String> findRelevantMemory(String question, List<String> memory) {
        if (memory == null || memory.isEmpty()) {
            return List.of();
        }

        boolean recall = RECALL.matcher(question).find();
        var query = keywords(question);
        return memory.stream()
                .filter(fact -> fact != null && !fact.isBlank())
                .map(String::strip)
                .distinct()
                .map(fact -> new MemoryMatch(fact, (int) keywords(fact).stream().filter(query::contains).count()))
                .filter(match -> recall || match.score() > 0)
                .sorted(Comparator.comparingInt(MemoryMatch::score).reversed())
                .limit(recall ? 20 : 10)
                .map(MemoryMatch::fact)
                .toList();
    }

    private Set<String> keywords(String text) {
        var words = WORDS.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT));
        var result = new HashSet<String>();
        while (words.find()) {
            String token = words.group();
            if (COMMON_WORDS.contains(token)) {
                continue;
            }
            String word = KOREAN_PARTICLE.matcher(token).replaceFirst("");
            if (word.length() >= 2 && !COMMON_WORDS.contains(word)) {
                result.add(word);
            }
        }
        return result;
    }

    private record MemoryMatch(String fact, int score) {}
}
