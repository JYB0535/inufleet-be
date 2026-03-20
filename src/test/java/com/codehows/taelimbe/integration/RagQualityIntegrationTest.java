package com.codehows.taelimbe.integration;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.transformers.TransformersEmbeddingModel;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RAG 품질 통합 테스트 (Testcontainers + pgvector)
 *
 * 실행 전제: Docker 환경 필요
 * 실행: ./gradlew test --tests "*.RagQualityIntegrationTest"
 */
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("RAG 품질 통합 테스트 (pgvector Testcontainers)")
class RagQualityIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
        DockerImageName.parse("pgvector/pgvector:pg16")
    )
        .withDatabaseName("testdb")
        .withUsername("test")
        .withPassword("test");

    private static PgVectorStore vectorStore;
    private static JdbcTemplate jdbcTemplate;
    private static EmbeddingModel embeddingModel;

    /**
     * 20개 질의 세트: 각 질의에 대한 기대 관련 청크ID 매핑
     * Recall = (관련 문서를 1개 이상 반환한 질의 수) / 20
     */
    private static final List<TestQuery> TEST_QUERIES = List.of(
        // ── 기존 10개 ──────────────────────────────────────────────────────────
        new TestQuery("배터리 용량이 얼마나 되나요?",        Set.of("spec-battery-1")),
        new TestQuery("청소 스케줄 설정 방법",               Set.of("manual-schedule-1")),
        new TestQuery("로봇 오류 코드 E01 의미",             Set.of("error-code-e01")),
        new TestQuery("물탱크 용량",                         Set.of("spec-water-1")),
        new TestQuery("청소 구역 등록하는 방법",             Set.of("manual-zone-1", "manual-zone-2")),
        new TestQuery("AS 문의 절차",                        Set.of("policy-as-1")),
        new TestQuery("충전 시간은 얼마나 걸리나요?",        Set.of("spec-charge-1")),
        new TestQuery("장애물 감지 센서 스펙",               Set.of("spec-sensor-1")),
        new TestQuery("정기 점검 주기",                      Set.of("manual-maintenance-1")),
        new TestQuery("앱에서 로봇 제어하는 방법",           Set.of("manual-app-1", "manual-app-2")),
        // ── 추가 10개 (총 20개) ────────────────────────────────────────────────
        new TestQuery("배터리 교체 방법",                    Set.of("spec-battery-3")),
        new TestQuery("청소 브러시는 어떻게 교체하나요",     Set.of("manual-clean-1")),
        new TestQuery("로봇 전원 끄는 방법",                 Set.of("manual-power-1")),
        new TestQuery("E02 오류가 떴어요",                   Set.of("error-code-e02")),
        new TestQuery("E03 코드 원인과 해결 방법",           Set.of("error-code-e03")),
        new TestQuery("WiFi 연결 설정 방법",                 Set.of("spec-wifi-1")),
        new TestQuery("로봇 무게와 크기 사양",               Set.of("spec-weight-1")),
        new TestQuery("브러시 점검은 얼마나 자주 해야 하나요", Set.of("manual-maintenance-1")),
        new TestQuery("앱에서 청소 완료 알림 받는 방법",     Set.of("manual-app-1", "manual-app-2")),
        new TestQuery("배터리 수명은 얼마나 되나요",         Set.of("spec-battery-1", "spec-battery-3"))
    );

    @BeforeAll
    static void setUpAll() throws Exception {
        // pgvector 확장 설치
        DataSource dataSource = new DriverManagerDataSource(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword()
        );
        jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("CREATE EXTENSION IF NOT EXISTS vector");

        // 로컬 임베딩 모델 초기화 (spring-ai-transformers 사용 - Gemini API 불필요)
        embeddingModel = new TransformersEmbeddingModel();
        ((TransformersEmbeddingModel) embeddingModel).afterPropertiesSet();

        // PgVectorStore 초기화 (dimensions=384: all-MiniLM-L6-v2 기본)
        vectorStore = PgVectorStore.builder(jdbcTemplate, embeddingModel)
            .initializeSchema(true)
            .dimensions(384)
            .build();
        vectorStore.afterPropertiesSet();

        // 테스트 문서 삽입
        insertTestDocuments();
    }

    @AfterAll
    static void tearDownAll() {
        // Testcontainers가 자동 정리
    }

    // ── K값별 recall 측정 ───────────────────────────────────────────────────

    @ParameterizedTest(name = "K={0}: 관련 문서 포함률(recall) 측정")
    @CsvSource({"2", "3", "5", "10"})
    @Order(1)
    @DisplayName("Top-K 별 Recall 측정 (20개 질의 세트 기준)")
    void testTopKRecall(int topK) {
        double recall = calculateRecall(topK, 0.0);

        System.out.printf("[K=%d] Recall: %.1f%% (%d/%d 질의에서 관련 문서 포함)%n",
            topK, recall * 100, (int)(recall * TEST_QUERIES.size()), TEST_QUERIES.size());

        // K가 클수록 recall이 높거나 같아야 함 (단조 증가)
        if (topK >= 5) {
            assertThat(recall).as("K=%d에서 recall은 K=2보다 높거나 같아야 함", topK)
                .isGreaterThanOrEqualTo(calculateRecall(2, 0.0));
        }
    }

    @Test
    @Order(2)
    @DisplayName("K=5 기준 Recall 측정 (20개 질의 세트, threshold=0.0)")
    void testK5RecallWith20Queries() {
        double recall = calculateRecall(5, 0.0);
        int hitCount = (int)(recall * TEST_QUERIES.size());

        System.out.printf("%n[K=5, 20개 질의 세트 Recall 측정]%n");
        System.out.printf("  Recall: %.1f%% (%d/%d 질의에서 관련 문서 포함)%n",
            recall * 100, hitCount, TEST_QUERIES.size());

        assertThat(recall)
            .as("K=5, 20개 질의, threshold=0.0 기준 recall")
            .isGreaterThan(0.0);
    }

    // ── 유사도 임계값별 Precision/Recall/F1 측정 ────────────────────────────

    @ParameterizedTest(name = "threshold={0}: Precision/Recall/F1 측정 (K=5)")
    @CsvSource({"0.50", "0.60", "0.65", "0.70", "0.72", "0.75", "0.80"})
    @Order(3)
    @DisplayName("유사도 임계값별 Precision/Recall/F1 측정")
    void testSimilarityThresholdMetrics(double threshold) {
        int topK = 5;
        QualityMetrics metrics = calculateMetrics(topK, threshold);

        System.out.printf("[threshold=%.2f, K=%d] Precision: %.3f, Recall: %.3f, F1: %.3f%n",
            threshold, topK, metrics.precision, metrics.recall, metrics.f1);

        // 임계값이 높을수록 precision이 높거나 같아야 함 (false positive 감소)
        // 임계값이 낮을수록 recall이 높거나 같아야 함 (false negative 감소)
        assertThat(metrics.f1).isBetween(0.0, 1.0);
        assertThat(metrics.precision).isBetween(0.0, 1.0);
        assertThat(metrics.recall).isBetween(0.0, 1.0);
    }

    // ── 임계값 미달 시 결과 없음 처리 ──────────────────────────────────────────

    @Test
    @Order(4)
    @DisplayName("매우 높은 임계값(0.99): 결과 없음 → hallucination 방지 경로")
    void testHighThresholdReturnsEmpty() {
        SearchRequest request = SearchRequest.builder()
            .query("배터리 용량")
            .topK(5)
            .similarityThreshold(0.99) // 극단적으로 높은 임계값
            .build();

        List<Document> results = vectorStore.similaritySearch(request);

        assertThat(results).as("임계값 0.99: 결과 없음으로 hallucination 방지")
            .isEmpty();
    }

    @Test
    @Order(5)
    @DisplayName("낮은 임계값(0.0): 모든 청크 반환 (K개)")
    void testLowThresholdReturnsResults() {
        SearchRequest request = SearchRequest.builder()
            .query("배터리")
            .topK(5)
            .similarityThreshold(0.0)
            .build();

        List<Document> results = vectorStore.similaritySearch(request);

        assertThat(results).isNotEmpty();
        assertThat(results).hasSizeLessThanOrEqualTo(5);
    }

    // ── pgvector 검색 지연시간 측정 ─────────────────────────────────────────

    @Test
    @Order(6)
    @DisplayName("pgvector 검색 지연시간 측정 (10회 반복 평균)")
    void testVectorSearchLatency() {
        int iterations = 10;
        long totalMs = 0;

        SearchRequest request = SearchRequest.builder()
            .query("청소 로봇 배터리 스펙 문의")
            .topK(5)
            .similarityThreshold(0.0)
            .build();

        // 워밍업
        vectorStore.similaritySearch(request);

        for (int i = 0; i < iterations; i++) {
            long start = System.currentTimeMillis();
            vectorStore.similaritySearch(request);
            totalMs += System.currentTimeMillis() - start;
        }

        double avgMs = (double) totalMs / iterations;
        System.out.printf("[pgvector 검색 지연시간] 평균: %.1fms (%d회 반복)%n", avgMs, iterations);

        // 테스트 컨테이너는 실서버보다 느릴 수 있으므로 넉넉한 임계값 사용
        assertThat(avgMs)
            .as("pgvector 검색 평균 지연시간")
            .isLessThan(500); // 컨테이너 환경 허용 임계값
    }

    // ── K=2 vs K=5 직접 비교 ─────────────────────────────────────────────────

    @Test
    @Order(7)
    @DisplayName("K=2 vs K=5 Recall 직접 비교")
    void testK2vsK5RecallComparison() {
        double recallK2 = calculateRecall(2, 0.0);
        double recallK5 = calculateRecall(5, 0.0);

        System.out.printf("[K=2 vs K=5 비교]%n");
        System.out.printf("  K=2 Recall: %.1f%%%n", recallK2 * 100);
        System.out.printf("  K=5 Recall: %.1f%%%n", recallK5 * 100);
        System.out.printf("  차이: +%.1f%% (K=5가 유리)%n", (recallK5 - recallK2) * 100);

        assertThat(recallK5)
            .as("K=5가 K=2보다 recall이 높거나 같아야 함 (더 많은 결과 검색)")
            .isGreaterThanOrEqualTo(recallK2);
    }

    @Test
    @Order(8)
    @DisplayName("threshold=0.5 vs threshold=0.72 품질 비교")
    void testThreshold050vsThreshold072Comparison() {
        int topK = 5;
        QualityMetrics metrics050 = calculateMetrics(topK, 0.5);
        QualityMetrics metrics072 = calculateMetrics(topK, 0.72);

        System.out.printf("[threshold=0.50 vs threshold=0.72 비교 (K=%d)]%n", topK);
        System.out.printf("  threshold=0.50: Precision=%.3f, Recall=%.3f, F1=%.3f%n",
            metrics050.precision, metrics050.recall, metrics050.f1);
        System.out.printf("  threshold=0.72: Precision=%.3f, Recall=%.3f, F1=%.3f%n",
            metrics072.precision, metrics072.recall, metrics072.f1);
        System.out.printf("  F1 차이: %+.3f (0.72가 %s)%n",
            metrics072.f1 - metrics050.f1,
            metrics072.f1 >= metrics050.f1 ? "유리" : "불리");
    }

    // ── 청킹 전략 비교 프레임워크 ──────────────────────────────────────────────

    @Test
    @Order(9)
    @DisplayName("청킹 전략 비교: chunkSize 설정별 검색 결과 수 비교")
    void testChunkingStrategyImpact() {
        System.out.printf("[청킹 전략 비교]%n");
        System.out.printf("  설정된 chunkSize: 500%n");
        System.out.printf("  overlap: TokenTextSplitter 미지원%n");

        // 현재 테스트에 삽입된 청크로 K=5 검색
        SearchRequest request = SearchRequest.builder()
            .query("청소 로봇 운영 매뉴얼")
            .topK(5)
            .similarityThreshold(0.0)
            .build();

        List<Document> results = vectorStore.similaritySearch(request);
        System.out.printf("  검색 결과 수: %d (topK=5)%n", results.size());

        assertThat(results).isNotNull();
    }

    // ── 유틸리티 메서드 ──────────────────────────────────────────────────────

    private static void insertTestDocuments() {
        List<Document> testDocuments = List.of(
            // ── 배터리 스펙 ──────────────────────────────────────────────────
            doc("spec-battery-1", "청소 로봇 배터리 스펙: 리튬이온 배터리, 용량 100Wh, 작동 시간 최대 4시간"),
            doc("spec-battery-2", "배터리 충전 방법: 전용 충전 스테이션 사용, 완충 시 배터리 잔량 표시등 녹색"),
            doc("spec-battery-3", "배터리 교체: 공인 서비스센터에서만 교체 가능, 배터리 수명 약 500회 충방전 사이클"),
            doc("spec-charge-1", "충전 시간: 완충까지 약 3시간 소요, 고속 충전 시 1.5시간"),
            // ── 매뉴얼 ───────────────────────────────────────────────────────
            doc("manual-schedule-1", "청소 스케줄 설정: 앱에서 시간대별 청소 구역과 반복 일정 지정 가능"),
            doc("manual-zone-1", "청소 구역 등록: 관리자 앱 → 매장 설정 → 구역 추가 → 경계선 그리기"),
            doc("manual-zone-2", "구역 편집 및 삭제: 등록된 구역을 길게 누르면 편집/삭제 메뉴 표시"),
            doc("manual-maintenance-1", "정기 점검 주기: 필터 교체 2주, 물탱크 청소 매일, 브러시 점검 1주"),
            doc("manual-app-1", "앱 연결: 로봇 전원 → 앱 열기 → 기기 추가 → QR 스캔"),
            doc("manual-app-2", "앱으로 수동 조작: 실시간 제어 탭에서 방향키로 직접 이동 가능"),
            doc("manual-clean-1", "청소 브러시 교체: 브러시 잠금 해제 → 기존 브러시 제거 → 새 브러시 장착 → 잠금 확인"),
            doc("manual-power-1", "전원 켜기/끄기: 상단 전원 버튼 3초 누르면 켜짐, 충전 중 강제 종료 금지"),
            // ── 오류 코드 ────────────────────────────────────────────────────
            doc("error-code-e01", "오류 코드 E01: 배터리 부족 경고. 충전 스테이션으로 복귀하거나 수동 충전 필요"),
            doc("error-code-e02", "오류 코드 E02: 물탱크 없음 또는 물 부족. 물탱크 장착 확인 후 물 보충 필요"),
            doc("error-code-e03", "오류 코드 E03: 브러시 모터 과부하. 브러시 이물질 제거 후 재시작"),
            // ── 제품 스펙 ────────────────────────────────────────────────────
            doc("spec-water-1", "물탱크 용량: 2.5L, 청소 모드 및 청소 구역 크기에 따라 1~2회 보충 필요"),
            doc("spec-sensor-1", "장애물 감지: LiDAR 센서(360도) + 초음파 센서, 감지 거리 최대 8m"),
            doc("spec-wifi-1", "WiFi 연결: 2.4GHz 전용, 앱 설정 → 네트워크 → 새 네트워크 추가 → SSID/비밀번호 입력"),
            doc("spec-weight-1", "제품 사양: 무게 8.5kg, 크기 340×340×98mm, 최대 이동 속도 0.8m/s"),
            // ── 정책 ─────────────────────────────────────────────────────────
            doc("policy-as-1", "AS 문의 절차: 앱 내 고객 지원 → 문의 유형 선택 → 사진 첨부 → 제출 후 24시간 내 답변")
        );

        vectorStore.add(testDocuments);
    }

    private static Document doc(String embedKey, String content) {
        return new Document(content, Map.of("embedKey", embedKey, "sourceType", "FILE"));
    }

    private double calculateRecall(int topK, double threshold) {
        int hitsWithRelevant = 0;

        for (TestQuery query : TEST_QUERIES) {
            SearchRequest request = SearchRequest.builder()
                .query(query.query)
                .topK(topK)
                .similarityThreshold(threshold)
                .build();

            List<Document> results = vectorStore.similaritySearch(request);
            Set<String> returnedKeys = getEmbedKeys(results);

            boolean hasAnyRelevant = query.relevantKeys.stream()
                .anyMatch(returnedKeys::contains);

            if (hasAnyRelevant) {
                hitsWithRelevant++;
            }
        }

        return (double) hitsWithRelevant / TEST_QUERIES.size();
    }

    private QualityMetrics calculateMetrics(int topK, double threshold) {
        int truePositives = 0;
        int falsePositives = 0;
        int falseNegatives = 0;

        for (TestQuery query : TEST_QUERIES) {
            SearchRequest request = SearchRequest.builder()
                .query(query.query)
                .topK(topK)
                .similarityThreshold(threshold)
                .build();

            List<Document> results = vectorStore.similaritySearch(request);
            Set<String> returnedKeys = getEmbedKeys(results);

            for (String key : returnedKeys) {
                if (query.relevantKeys.contains(key)) {
                    truePositives++;
                } else {
                    falsePositives++;
                }
            }

            for (String relevantKey : query.relevantKeys) {
                if (!returnedKeys.contains(relevantKey)) {
                    falseNegatives++;
                }
            }
        }

        double precision = (truePositives + falsePositives) == 0 ? 0
            : (double) truePositives / (truePositives + falsePositives);
        double recall = (truePositives + falseNegatives) == 0 ? 0
            : (double) truePositives / (truePositives + falseNegatives);
        double f1 = (precision + recall) == 0 ? 0
            : 2 * precision * recall / (precision + recall);

        return new QualityMetrics(precision, recall, f1);
    }

    private Set<String> getEmbedKeys(List<Document> documents) {
        Set<String> keys = new HashSet<>();
        for (Document doc : documents) {
            Object key = doc.getMetadata().get("embedKey");
            if (key != null) {
                keys.add(key.toString());
            }
        }
        return keys;
    }

    // ── 내부 타입 ─────────────────────────────────────────────────────────────

    record TestQuery(String query, Set<String> relevantKeys) {}

    record QualityMetrics(double precision, double recall, double f1) {}
}
