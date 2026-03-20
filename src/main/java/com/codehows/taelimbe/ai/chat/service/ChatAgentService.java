package com.codehows.taelimbe.ai.chat.service;

import com.codehows.taelimbe.common.service.SseService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * AI 채팅 Agent 서비스입니다.
 * VectorStore를 통한 RAG(Retrieval-Augmented Generation)를 수행합니다.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ChatAgentService {

    // ── Bean 의존성 (final → @RequiredArgsConstructor 대상) ──────────────────
    private final ChatModel chatModel;
    private final ChatMemory chatMemory;
    private final VectorStore vectorStore;
    private final AiChatService aiChatService;
    private final SseService sseService;

    // ── @Value 필드 주입 (non-final) ─────────────────────────────────────────
    @Value("${rag.max-results:2}")
    private int ragMaxResults;

    @Value("${rag.min-score:0.5}")
    private double ragMinScore;

    @Value("classpath:prompts/chat-system.txt")
    private Resource chatSystemPromptResource;

    // ── @PostConstruct 에서 초기화 (non-final) ────────────────────────────────
    private ChatClient chatClient;
    private String systemMessage;

    @PostConstruct
    private void init() throws IOException {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultAdvisors(
                        MessageChatMemoryAdvisor.builder(chatMemory).build()
                )
                .build();
        this.systemMessage = chatSystemPromptResource.getContentAsString(StandardCharsets.UTF_8);
    }

    private record RetrievalResult(String context, List<Map<String, Object>> sources) {}

    @Async
    public void process(String conversationId, String message, Long userId) {
        // 사용자 메시지 저장
        aiChatService.saveUserMessage(conversationId, userId, message);

        try {
            // RAG: 텍스트 컨텍스트 + 출처 메타데이터 함께 검색
            RetrievalResult retrieval = retrieveContextWithSources(message);

            // 컨텍스트가 있으면 메시지에 추가
            String augmentedMessage = retrieval.context().isEmpty()
                    ? message
                    : "참고 정보:\n" + retrieval.context() + "\n\n사용자 질문: " + message;

            // Spring AI ChatClient로 스트리밍 호출
            Flux<String> responseFlux = chatClient.prompt()
                    .system(systemMessage)
                    .user(augmentedMessage)
                    .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                    .stream()
                    .content();

            // 토큰마다 SSE "token" 이벤트 전송하면서 전체 응답 누적
            StringBuilder fullResponse = new StringBuilder();
            responseFlux
                    .doOnNext(token -> {
                        if (token != null && !token.isEmpty()) {
                            // Spring AI(Gemini)가 리터럴 \n 시퀀스로 반환하는 경우 실제 개행으로 정규화
                            String normalizedToken = token.replace("\\n", "\n");
                            fullResponse.append(normalizedToken);
                            // SSE data 필드에 실제 개행 문자는 스트림을 깨뜨리므로 이스케이프 후 전송
                            String sseToken = normalizedToken.replace("\n", "\\n");
                            sseService.sendEvent(conversationId, "token", sseToken);
                        }
                    })
                    .blockLast(Duration.ofMinutes(3));  // @Async 스레드에서 대기 (허용)

            // DB 저장
            aiChatService.saveAiMessage(conversationId, userId, fullResponse.toString(), retrieval.sources());

            // 출처 전송 (검색 결과가 있는 경우만)
            if (!retrieval.sources().isEmpty()) {
                sseService.sendEvent(conversationId, "sources", retrieval.sources());
            }

            // 완료 신호
            sseService.sendEvent(conversationId, "done", "");
            sseService.complete(conversationId);

        } catch (Exception e) {
            log.error("AI 처리 오류", e);
            sseService.completeWithError(conversationId, e);
        }
    }

    /**
     * 벡터 스토어에서 쿼리와 관련된 컨텍스트 및 출처 메타데이터를 검색합니다.
     */
    private RetrievalResult retrieveContextWithSources(String query) {
        try {
            SearchRequest searchRequest = SearchRequest.builder()
                    .query(query)
                    .topK(ragMaxResults)
                    .similarityThreshold(ragMinScore)
                    .build();

            List<Document> results = vectorStore.similaritySearch(searchRequest);

            if (results == null || results.isEmpty()) {
                return new RetrievalResult("", List.of());
            }

            String context = results.stream()
                    .map(Document::getText)
                    .collect(Collectors.joining("\n\n"));

            List<Map<String, Object>> sources = results.stream()
                    .map(doc -> extractSource(doc.getMetadata()))
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());

            return new RetrievalResult(context, sources);

        } catch (Exception e) {
            log.warn("벡터 검색 실패", e);
            return new RetrievalResult("", List.of());
        }
    }

    private Map<String, Object> extractSource(Map<String, Object> metadata) {
        if (metadata == null) return null;
        String sourceType = (String) metadata.get("sourceType");
        if (sourceType == null) return null;

        Map<String, Object> source = new LinkedHashMap<>();
        source.put("sourceType", sourceType);

        if ("FILE".equals(sourceType)) {
            source.put("fileName", metadata.get("fileName"));
            source.put("extension", metadata.get("extension"));
        } else if ("QNA".equals(sourceType)) {
            source.put("qnaId", metadata.get("qnaId"));
        }

        return source;
    }
}
