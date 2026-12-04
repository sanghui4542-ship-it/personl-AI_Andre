package com.personal.ai;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
class ChatMemoryIntegrationTests {
    private static HttpServer ollama;
    private static final AtomicReference<Reply> reply = new AtomicReference<>();
    private static final AtomicReference<String> requestBody = new AtomicReference<>();

    @Autowired
    WebApplicationContext context;
    MockMvc mvc;

    @DynamicPropertySource
    static void ollamaProperties(DynamicPropertyRegistry registry) throws IOException {
        ollama = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ollama.createContext("/api/tags", exchange -> {
            byte[] body = """
                    {"models":[{"name":"test-chat:latest","size":123}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (exchange) {
                exchange.getResponseBody().write(body);
            }
        });
        ollama.createContext("/api/chat", exchange -> {
            try (exchange) {
                requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                Reply next = reply.get();
                byte[] body = next.body().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(next.status(), body.length);
                exchange.getResponseBody().write(body);
            }
        });
        ollama.start();
        registry.add("andre.ollama.url", () -> "http://127.0.0.1:" + ollama.getAddress().getPort());
        registry.add("andre.ollama.chat-model", () -> "test-chat");
        registry.add("andre.ollama.memory-model", () -> "test-memory");
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        reply.set(new Reply(200, """
                {"message":{"content":"<think>추론</think> 확인했습니다."}}
                """));
    }

    @AfterAll
    static void stopServer() {
        if (ollama != null) ollama.stop(0);
    }

    @Test
    void connectionChecksTheConfiguredModelsIndividually() throws Exception {
        mvc.perform(get("/api/chat/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ollamaReachable").value(true))
                .andExpect(jsonPath("$.chatModelAvailable").value(true))
                .andExpect(jsonPath("$.memoryModelAvailable").value(false));
    }

    @Test
    void chatMatchesKoreanParticlesAndExcludesUnrelatedMemories() throws Exception {
        mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content("""
                {"message":"매운 음식은 어때?","memory":["저는 매운 음식을 못 먹어요.","제 취미는 기타입니다."]}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("확인했습니다."));
        assertTrue(requestBody.get().contains("test-chat"));
        assertTrue(requestBody.get().contains("매운 음식을 못 먹어요"));
        assertFalse(requestBody.get().contains("기타입니다"));
    }

    @Test
    void missingModelAndInvalidInputHaveDifferentStatuses() throws Exception {
        mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content("""
                {"message":" "}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").isString());

        reply.set(new Reply(404, """
                {"error":"model missing"}
                """));
        mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content("""
                {"message":"안녕"}
                """))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Ollama 모델을 찾을 수 없습니다. (test-chat)"));
    }

    @Test
    void explicitPreferenceQuestionCanRecallAFactWithoutTheCategoryWord() throws Exception {
        mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content("""
                {"message":"내가 좋아하는 과일은?","memory":["나는 딸기를 좋아해."]}
                """))
                .andExpect(status().isOk());
        assertTrue(requestBody.get().contains("나는 딸기를 좋아해"));
    }

    @Test
    void generalQuestionDoesNotMatchOnlyOnPreferenceWords() throws Exception {
        mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content("""
                {"message":"사람들이 좋아하는 과일 추천해 줘","memory":["나는 재즈를 좋아하는 편이야."]}
                """))
                .andExpect(status().isOk());
        assertFalse(requestBody.get().contains("나는 재즈를 좋아하는 편이야"));
    }

    @Test
    void memoryDistinguishesNoFactsFromIncompleteResults() throws Exception {
        reply.set(new Reply(200, """
                {"message":{"content":"NONE"},"done_reason":"stop"}
                """));
        mvc.perform(post("/api/memory/extract").contentType(MediaType.APPLICATION_JSON).content("""
                {"message":"안녕"}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.facts").isEmpty());
        assertTrue(requestBody.get().contains("test-memory"));

        reply.set(new Reply(200, """
                {"message":{"content":"FACT: 일부 결과"},"done_reason":"length"}
                """));
        mvc.perform(post("/api/memory/organize").contentType(MediaType.APPLICATION_JSON).content("""
                {"memory":["Java를 공부한다.","Spring Boot를 공부한다."]}
                """))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").isString());
    }

    @Test
    void streamsVisibleChunksAndCompletionWithoutThinkingText() throws Exception {
        reply.set(new Reply(200, """
                {"message":{"content":"<thi"},"done":false}
                {"message":{"content":"nk>내부 추론</think>딸기"},"done":false}
                {"message":{"content":"예요."},"done":false}
                {"message":{"content":""},"done":true}
                """));
        var pending = mvc.perform(post("/api/chat/stream").contentType(MediaType.APPLICATION_JSON).content("""
                {"message":"내가 좋아하는 과일은?","memory":["나는 딸기를 좋아해."]}
                """)).andExpect(request().asyncStarted()).andReturn();
        String body = mvc.perform(asyncDispatch(pending)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(body.contains("{\"text\":\"딸기\"}\n{\"text\":\"예요.\"}\n{\"done\":true}"));
        assertFalse(body.contains("내부 추론"));
        assertTrue(requestBody.get().contains("\"stream\":true"));
    }

    @Test
    void answersAnUnknownPreferenceWithoutCallingOllama() throws Exception {
        requestBody.set(null);
        var pending = mvc.perform(post("/api/chat/stream").contentType(MediaType.APPLICATION_JSON).content("""
                {"message":"내가 좋아하는 과일은?","history":[{"role":"assistant","content":"힌트는 바나나!"}]}
                """)).andExpect(request().asyncStarted()).andReturn();
        String body = mvc.perform(asyncDispatch(pending)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(body.contains("아직 네 취향을 모르겠어."));
        assertTrue(body.contains("{\"done\":true}"));
        org.junit.jupiter.api.Assertions.assertNull(requestBody.get());
    }

    private record Reply(int status, String body) {}
}
