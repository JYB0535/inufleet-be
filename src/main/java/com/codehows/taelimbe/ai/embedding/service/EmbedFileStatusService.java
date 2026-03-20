package com.codehows.taelimbe.ai.embedding.service;

import com.codehows.taelimbe.ai.embedding.entity.EmbedFile;
import com.codehows.taelimbe.ai.embedding.repository.EmbedFileRepository;
import com.codehows.taelimbe.common.service.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;


@Service
@RequiredArgsConstructor
@Slf4j
public class EmbedFileStatusService {

    private final EmbedFileRepository embedFileRepository;
    private final EmbeddingStoreManager embeddingStoreManager;
    private final FileService fileService;


    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markDone(Long id, String embedKey) {
        EmbedFile file = embedFileRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("EmbedFile not found: id=" + id));
        file.markDone(embedKey);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(Long id, Path filePath, String embedKey) {
        EmbedFile file = embedFileRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("EmbedFile not found: id=" + id));
        file.markFailed();  // 상태를 FAILED로 표시

        // 임베딩 실패 시점에 embedKey를 직접 전달받아 부분 저장된 벡터 데이터 정리
        if (embedKey != null) {
            embeddingStoreManager.deleteDocuments(embedKey);
        }

        try {
            fileService.delete(filePath);
        } catch (Exception e) {
            log.error("파일 삭제 실패: {}", filePath, e);
        }

        log.warn("임베딩 실패: 파일={} (id={}) 상태를 FAILED로 설정", file.getOriginalName(), file.getId());
    }
}
