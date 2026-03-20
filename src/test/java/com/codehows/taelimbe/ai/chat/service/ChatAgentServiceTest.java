package com.codehows.taelimbe.ai.chat.service;

import com.codehows.taelimbe.common.service.SseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * ChatAgentService 단위 테스트
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ChatAgentService - RAG 파이프라인 단위 테스트")
class ChatAgentServiceTest {

    @Mock
    private ChatModel chatModel;
    @Mock
    private ChatMemory chatMemory;
    @Mock
    private VectorStore vectorStore;
    @Mock
    private AiChatService aiChatService;
    @Mock
    private SseService sseService;

    @Captor
    private ArgumentCaptor<SearchRequest> searchRequestCaptor;

    private ChatAgentService chatAgentService;

    @BeforeEach
    void setUp() {
        chatAgentService = new ChatAgentService(chatModel, chatMemory, vectorStore, aiChatService, sseService);
    }

    // ── RAG 파라미터 검증 ────────────────────────────────────────────────────

    @Nested
    @DisplayName("RAG 검색 파라미터 검증")
    class RagParameterTests {

        @Test
        @DisplayName("ragMaxResults=5, ragMinScore=0.72 필드 설정 확인")
        void ragParameterFields() {
            ReflectionTestUtils.setField(chatAgentService, "ragMaxResults", 5);
            ReflectionTestUtils.setField(chatAgentService, "ragMinScore", 0.72);

            int actualMaxResults = (int) ReflectionTestUtils.getField(chatAgentService, "ragMaxResults");
            double actualMinScore = (double) ReflectionTestUtils.getField(chatAgentService, "ragMinScore");

            assertThat(actualMaxResults).isEqualTo(5);
            assertThat(actualMinScore).isEqualTo(0.72);
        }
    }

    // ── SearchRequest 구성 검증 ───────────────────────────────────────────────

    @Nested
    @DisplayName("SearchRequest 구성 검증")
    class SearchRequestTests {

        @Test
        @DisplayName("SearchRequest topK, similarityThreshold 가 ragMaxResults, ragMinScore 로 설정됨")
        void searchRequestUsesConfiguredValues() {
            ReflectionTestUtils.setField(chatAgentService, "ragMaxResults", 5);
            ReflectionTestUtils.setField(chatAgentService, "ragMinScore", 0.72);

            // VectorStore가 빈 결과 반환 (context 없음 케이스)
            when(vectorStore.similaritySearch(searchRequestCaptor.capture()))
                .thenReturn(List.of());

            // retrieveContextWithSources 간접 호출 (private → reflection으로 직접 테스트)
            ReflectionTestUtils.invokeMethod(chatAgentService, "retrieveContextWithSources", "테스트 쿼리");

            SearchRequest capturedRequest = searchRequestCaptor.getValue();
            assertThat(capturedRequest.getTopK()).isEqualTo(5);
            assertThat(capturedRequest.getSimilarityThreshold()).isEqualTo(0.72);
            assertThat(capturedRequest.getQuery()).isEqualTo("테스트 쿼리");
        }

        @Test
        @DisplayName("SearchRequest 구성 - 다른 K, threshold 조합")
        void searchRequestWithAlternativeValues() {
            ReflectionTestUtils.setField(chatAgentService, "ragMaxResults", 2);
            ReflectionTestUtils.setField(chatAgentService, "ragMinScore", 0.5);

            when(vectorStore.similaritySearch(searchRequestCaptor.capture()))
                .thenReturn(List.of());

            ReflectionTestUtils.invokeMethod(chatAgentService, "retrieveContextWithSources", "테스트 질의");

            SearchRequest capturedRequest = searchRequestCaptor.getValue();
            assertThat(capturedRequest.getTopK()).isEqualTo(2);
            assertThat(capturedRequest.getSimilarityThreshold()).isEqualTo(0.5);
        }
    }

    // ── RAG 결과 처리 ─────────────────────────────────────────────────────────

    @Nested
    @DisplayName("RAG 결과 처리 검증")
    class RagResultProcessingTests {

        @Test
        @DisplayName("검색 결과 있을 때: context 문자열 조합 확인")
        void retrievalWithResults() {
            ReflectionTestUtils.setField(chatAgentService, "ragMaxResults", 2);
            ReflectionTestUtils.setField(chatAgentService, "ragMinScore", 0.5);

            Document doc1 = new Document("청소 로봇 사양: 배터리 용량 100Wh");
            Document doc2 = new Document("운영 정책: 매일 08:00 스케줄 청소");

            when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(doc1, doc2));

            Object result = ReflectionTestUtils.invokeMethod(
                chatAgentService, "retrieveContextWithSources", "배터리 사양 알려줘");

            // RetrievalResult record의 context 필드 확인 (reflection)
            String context = (String) ReflectionTestUtils.invokeGetterMethod(result, "context");
            assertThat(context)
                .contains("청소 로봇 사양")
                .contains("운영 정책")
                .contains("\n\n"); // 문서 간 구분자
        }

        @Test
        @DisplayName("검색 결과 없을 때: 빈 context 반환 (hallucination 방지 경로)")
        void retrievalWithNoResults() {
            ReflectionTestUtils.setField(chatAgentService, "ragMaxResults", 2);
            ReflectionTestUtils.setField(chatAgentService, "ragMinScore", 0.72);

            when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of());

            Object result = ReflectionTestUtils.invokeMethod(
                chatAgentService, "retrieveContextWithSources", "관련 없는 질문");

            String context = (String) ReflectionTestUtils.invokeGetterMethod(result, "context");
            assertThat(context).isEmpty();
        }

        @Test
        @DisplayName("VectorStore 예외 발생 시: 빈 결과 반환 (fallback, 예외 미전파)")
        void vectorStoreExceptionFallback() {
            ReflectionTestUtils.setField(chatAgentService, "ragMaxResults", 2);
            ReflectionTestUtils.setField(chatAgentService, "ragMinScore", 0.5);

            when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenThrow(new RuntimeException("벡터 DB 연결 실패"));

            // 예외가 전파되지 않고 빈 결과 반환해야 함
            Object result = ReflectionTestUtils.invokeMethod(
                chatAgentService, "retrieveContextWithSources", "질문");

            String context = (String) ReflectionTestUtils.invokeGetterMethod(result, "context");
            assertThat(context).isEmpty();
        }

        @Test
        @DisplayName("FILE 타입 출처 메타데이터 추출 검증")
        void fileSourceExtraction() {
            ReflectionTestUtils.setField(chatAgentService, "ragMaxResults", 2);
            ReflectionTestUtils.setField(chatAgentService, "ragMinScore", 0.5);

            Document docWithFileMeta = new Document(
                "파일 내용",
                Map.of(
                    "sourceType", "FILE",
                    "fileName", "매뉴얼.pdf",
                    "extension", "pdf"
                )
            );

            when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(docWithFileMeta));

            Object result = ReflectionTestUtils.invokeMethod(
                chatAgentService, "retrieveContextWithSources", "매뉴얼 내용");

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> sources =
                (List<Map<String, Object>>) ReflectionTestUtils.invokeGetterMethod(result, "sources");

            assertThat(sources).hasSize(1);
            assertThat(sources.get(0))
                .containsEntry("sourceType", "FILE")
                .containsEntry("fileName", "매뉴얼.pdf")
                .containsEntry("extension", "pdf");
        }

        @Test
        @DisplayName("QNA 타입 출처 메타데이터 추출 검증")
        void qnaSourceExtraction() {
            ReflectionTestUtils.setField(chatAgentService, "ragMaxResults", 2);
            ReflectionTestUtils.setField(chatAgentService, "ragMinScore", 0.5);

            Document docWithQnaMeta = new Document(
                "Q&A 내용",
                Map.of("sourceType", "QNA", "qnaId", "abc-123")
            );

            when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(docWithQnaMeta));

            Object result = ReflectionTestUtils.invokeMethod(
                chatAgentService, "retrieveContextWithSources", "질문");

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> sources =
                (List<Map<String, Object>>) ReflectionTestUtils.invokeGetterMethod(result, "sources");

            assertThat(sources).hasSize(1);
            assertThat(sources.get(0))
                .containsEntry("sourceType", "QNA")
                .containsEntry("qnaId", "abc-123");
        }

        @Test
        @DisplayName("sourceType 없는 메타데이터 → 출처에서 제외")
        void sourceExcludedWhenNoSourceType() {
            ReflectionTestUtils.setField(chatAgentService, "ragMaxResults", 2);
            ReflectionTestUtils.setField(chatAgentService, "ragMinScore", 0.5);

            Document docNoMeta = new Document("메타 없는 내용", Map.of("someKey", "someValue"));

            when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(docNoMeta));

            Object result = ReflectionTestUtils.invokeMethod(
                chatAgentService, "retrieveContextWithSources", "질문");

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> sources =
                (List<Map<String, Object>>) ReflectionTestUtils.invokeGetterMethod(result, "sources");

            assertThat(sources).isEmpty();
        }

        @Test
        @DisplayName("중복 출처 제거 (distinct): 동일 파일 여러 청크 → 출처 1건")
        void duplicateSourcesDeduplication() {
            ReflectionTestUtils.setField(chatAgentService, "ragMaxResults", 5);
            ReflectionTestUtils.setField(chatAgentService, "ragMinScore", 0.5);

            Map<String, Object> sameMeta = Map.of(
                "sourceType", "FILE", "fileName", "동일파일.pdf", "extension", "pdf"
            );
            Document chunk1 = new Document("청크 1", sameMeta);
            Document chunk2 = new Document("청크 2", sameMeta);

            when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(chunk1, chunk2));

            Object result = ReflectionTestUtils.invokeMethod(
                chatAgentService, "retrieveContextWithSources", "질문");

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> sources =
                (List<Map<String, Object>>) ReflectionTestUtils.invokeGetterMethod(result, "sources");

            // 동일한 출처는 1건으로 중복 제거
            assertThat(sources).hasSize(1);
        }
    }
}
