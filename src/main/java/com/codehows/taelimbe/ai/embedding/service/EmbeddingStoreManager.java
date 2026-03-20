package com.codehows.taelimbe.ai.embedding.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Spring AI VectorStore 기반 벡터 저장소 관리 컴포넌트.
 * pgvector를 백엔드로 사용하며, Spring AI의 표준 API를 활용합니다.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class EmbeddingStoreManager {

    private final VectorStore vectorStore;
    private final JdbcTemplate jdbcTemplate;

    public Set<String> findAllStoredEmbedKeys() {
        return new HashSet<>(jdbcTemplate.queryForList(
                "SELECT DISTINCT metadata->>'embedKey' FROM spring_ai_vector_store WHERE metadata->>'embedKey' IS NOT NULL",
                String.class
        ));
    }

    /**
     * 문서들을 벡터 저장소에 추가합니다.
     *
     * @param documents 저장할 문서 목록
     */
    public void addDocuments(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            log.debug("저장할 문서가 없습니다.");
            return;
        }

        log.info("벡터 데이터 저장 시작 ({}건)", documents.size());

        try {
            vectorStore.add(documents);
            log.info("벡터 데이터 저장 완료");
        } catch (Exception e) {
            log.error("벡터 데이터 저장 중 오류 발생", e);
            throw new RuntimeException("벡터 데이터 저장 실패", e);
        }
    }

    /**
     * 특정 embedKey에 해당하는 벡터 데이터를 삭제합니다.
     * metadata의 'embedKey' 필드로 매칭합니다.
     *
     * @param embedKey 삭제할 문서의 키
     * @return 삭제 성공 여부
     */
    public boolean deleteDocuments(String embedKey) {
        if (embedKey == null || embedKey.isBlank()) {
            log.warn("삭제할 키가 비어있습니다.");
            return false;
        }

        log.info("벡터 데이터 삭제 시작 (embedKey={})", embedKey);

        try {
            FilterExpressionBuilder builder = new FilterExpressionBuilder();
            Filter.Expression filter = builder.eq("embedKey", embedKey).build();
            vectorStore.delete(filter);
            log.info("벡터 데이터 삭제 완료 (embedKey={})", embedKey);
            return true;
        } catch (Exception e) {
            log.warn("벡터 데이터 삭제 중 오류 (embedKey={}): {}", embedKey, e.getMessage());
            return false;
        }
    }
}
