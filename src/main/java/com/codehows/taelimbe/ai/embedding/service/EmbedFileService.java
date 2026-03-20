package com.codehows.taelimbe.ai.embedding.service;

import com.codehows.taelimbe.ai.embedding.dto.EmbedFileResponse;
import com.codehows.taelimbe.ai.embedding.entity.EmbedFile;
import com.codehows.taelimbe.ai.embedding.repository.EmbedFileRepository;
import com.codehows.taelimbe.common.service.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmbedFileService {

    private final EmbedFileRepository embedFileRepository;
    private final EmbeddingStoreManager embeddingStoreManager;
    private final EmbeddingService embeddingService;
    private final EmbedFileStatusService embedFileStatusService;
    private final FileService fileService;

    @Transactional(readOnly = true)
    public Page<EmbedFileResponse> getFiles(Pageable pageable) {
        return embedFileRepository.findAll(pageable)
                .map(EmbedFileResponse::from);
    }

    @Transactional(readOnly = true)
    public EmbedFile getFileById(Long id) {
        return embedFileRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("파일이 존재하지 않습니다. id=" + id));
    }

    @Transactional
    public EmbedFileResponse uploadAndEmbed(MultipartFile file, String embedKey) {

        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) {
            throw new IllegalArgumentException("파일 이름이 없습니다.");
        }

        if (embedFileRepository.existsByOriginalName(originalName)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "이미 등록된 파일입니다: " + originalName
            );
        }

        String extension = originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase();
        String storedName = UUID.randomUUID() + "." + extension;

        // 1. DB 레코드 먼저 저장 — 파일 저장 실패 시 @Transactional이 자동 롤백
        EmbedFile embedFile = EmbedFile.uploaded(originalName, storedName, extension, file.getSize());
        embedFile.markEmbedding();
        embedFileRepository.save(embedFile);
        Long embedFileId = embedFile.getId();

        // 2. 로컬 파일 저장 — 실패 시 RuntimeException으로 변환해 트랜잭션 롤백 유도
        Path filePath;
        try {
            filePath = fileService.save(file, storedName);
        } catch (IOException e) {
            throw new RuntimeException("파일 저장 실패", e);
        }

        // 3. T1 커밋 완료 후 비동기 임베딩 시작 — REQUIRES_NEW가 커밋된 row를 볼 수 있도록 보장
        final Path finalFilePath = filePath;
        final String finalEmbedKey = embedKey;
        final String finalOriginalName = originalName;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                embeddingService.embedAndStoreFile(finalFilePath, finalEmbedKey, embedFileId, finalOriginalName)
                        .whenComplete((r, ex) -> {
                            if (ex == null) embedFileStatusService.markDone(embedFileId, finalEmbedKey);
                            else embedFileStatusService.markFailed(embedFileId, finalFilePath, finalEmbedKey);
                        });
            }
        });

        return EmbedFileResponse.from(embedFile);
    }


    @Transactional
    public void deleteFile(Long id) {

        EmbedFile file = embedFileRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("파일이 존재하지 않습니다. id=" + id));

        String storedName = file.getStoredName();
        String embedKey = file.getEmbedKey();

        // 1. 벡터 삭제 (best-effort — 실패해도 스케줄러가 정리)
        if (embedKey != null) embeddingStoreManager.deleteDocuments(embedKey);

        // 2. DB 레코드 삭제 (트랜잭션 보호)
        embedFileRepository.delete(file);

        // 3. 로컬 파일 삭제 (best-effort — DB는 이미 정리됨, 파일 고아는 허용 가능한 트레이드오프)
        Path filePath = fileService.resolvePath(storedName);
        try {
            fileService.delete(filePath);
        } catch (Exception e) {
            log.warn("로컬 파일 삭제 실패 (id={}, path={}): {}", id, filePath, e.getMessage());
        }
    }
}
