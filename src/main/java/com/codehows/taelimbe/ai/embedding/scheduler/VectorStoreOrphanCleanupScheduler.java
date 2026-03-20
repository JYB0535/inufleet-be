package com.codehows.taelimbe.ai.embedding.scheduler;

import com.codehows.taelimbe.ai.embedding.repository.EmbedFileRepository;
import com.codehows.taelimbe.ai.embedding.repository.EmbedRepository;
import com.codehows.taelimbe.ai.embedding.service.EmbeddingStoreManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class VectorStoreOrphanCleanupScheduler {

    private final EmbeddingStoreManager embeddingStoreManager;
    private final EmbedRepository embedRepository;
    private final EmbedFileRepository embedFileRepository;

    @Scheduled(cron = "0 0 2 * * *", zone = "Asia/Seoul")
    public void cleanupOrphanVectors() {
        log.info("고아 벡터 정리 시작");
        try {
            // 1. DB 기준 유효한 embedKey 수집
            Set<String> validKeys = new HashSet<>();
            validKeys.addAll(embedRepository.findAllEmbedKeys());
            validKeys.addAll(embedFileRepository.findAllEmbedKeys());

            // 2. pgvector에 실제로 저장된 embedKey 수집
            Set<String> storedKeys = embeddingStoreManager.findAllStoredEmbedKeys();

            // 3. 고아 = pgvector에 있지만 DB에 없는 key
            storedKeys.removeAll(validKeys);

            if (storedKeys.isEmpty()) {
                log.info("고아 벡터 없음");
                return;
            }

            log.info("고아 벡터 정리 대상: {}건", storedKeys.size());
            storedKeys.forEach(embeddingStoreManager::deleteDocuments);
            log.info("고아 벡터 정리 완료");
        } catch (Exception e) {
            log.error("고아 벡터 정리 중 오류 발생", e);
        }
    }
}
