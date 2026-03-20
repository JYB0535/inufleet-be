package com.codehows.taelimbe.ai.embedding.service;

import com.codehows.taelimbe.ai.embedding.entity.Embed;
import com.codehows.taelimbe.ai.embedding.repository.EmbedRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * 텍스트 임베딩 및 벡터 저장소 관리를 담당하는 서비스입니다.
 * Spring AI의 TikaDocumentReader를 사용하여 다양한 파일 형식을 범용적으로 처리합니다.
 * 지원 형식: PDF, Word(doc/docx), Excel(xls/xlsx), PowerPoint(ppt/pptx), HTML, TXT, CSV 등
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EmbeddingService {

    private final EmbeddingStoreManager embeddingStoreManager;
    private final TokenTextSplitter tokenTextSplitter;
    private final EmbedRepository embedRepository;

    @Value("${embedding.file.batch.size:50}")
    private int embeddingFileBatchSize;

    /**
     * TikaDocumentReader를 사용하여 다양한 파일 형식을 범용적으로 임베딩합니다.
     * 지원 형식: PDF, Word, Excel, PowerPoint, HTML, TXT, CSV, RTF 등
     *
     * @param filePath 임베딩할 파일 경로
     * @param embedKey 임베딩 식별 키
     * @param fileId   DB의 EmbedFile.id
     */
    @Async("embeddingExecutor")
    public CompletableFuture<Void> embedAndStoreFile(Path filePath, String embedKey, Long fileId, String originalName) {
        String storedName = filePath.getFileName().toString();
        String extension = storedName.contains(".")
                ? storedName.substring(storedName.lastIndexOf('.') + 1).toLowerCase()
                : "";
        log.info("파일 임베딩 시작 (Tika): {} (stored: {})", originalName, storedName);

        try {
            Resource resource = new FileSystemResource(filePath.toFile());
            TikaDocumentReader tikaReader = new TikaDocumentReader(resource);
            List<Document> tikaDocuments = tikaReader.get();

            List<Document> buffer = new ArrayList<>(embeddingFileBatchSize);
            int chunkCounter = 1;
            String uploadedAt = LocalDateTime.now().toString();

            for (Document tikaDoc : tikaDocuments) {
                String content = tikaDoc.getText();
                if (content == null || content.isBlank()) {
                    continue;
                }

                List<Document> splitDocs = splitText(content);

                for (Document splitDoc : splitDocs) {
                    Map<String, Object> metadata = new HashMap<>(tikaDoc.getMetadata());
                    metadata.put("embedKey", embedKey);
                    metadata.put("fileId", fileId);
                    metadata.put("fileName", originalName);
                    metadata.put("extension", extension);
                    metadata.put("sourceType", "FILE");
                    metadata.put("chunk", chunkCounter++);
                    metadata.put("uploadedAt", uploadedAt);

                    buffer.add(new Document(splitDoc.getText(), metadata));

                    if (buffer.size() >= embeddingFileBatchSize) {
                        embeddingStoreManager.addDocuments(new ArrayList<>(buffer));
                        buffer.clear();
                    }
                }
            }

            if (!buffer.isEmpty()) {
                embeddingStoreManager.addDocuments(new ArrayList<>(buffer));
            }

            log.info("파일 임베딩 완료 (originalName={}, embedKey={}, chunks={})", originalName, embedKey, chunkCounter - 1);

        } catch (Exception e) {
            log.error("파일 임베딩 실패: {}", originalName, e);
            throw new RuntimeException(e);
        }

        return CompletableFuture.completedFuture(null);
    }

    // QnA 임베딩
    public String embedQna(String text, Long qnaId) {
        String key = UUID.randomUUID().toString();

        List<Document> splitDocs = splitText(text);
        String createdAt = LocalDateTime.now().toString();

        List<Document> documents = new ArrayList<>();
        for (int i = 0; i < splitDocs.size(); i++) {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("embedKey", key);
            metadata.put("qnaId", qnaId);
            metadata.put("sourceType", "QNA");
            metadata.put("chunk", i + 1);
            metadata.put("createdAt", createdAt);

            documents.add(new Document(splitDocs.get(i).getText(), metadata));
        }

        embeddingStoreManager.addDocuments(documents);

        Embed embed = Embed.createText(key, text, qnaId);
        embedRepository.save(embed);

        log.info("QnA embedding completed (key={})", key);
        return key;
    }

    public void replaceQnaEmbedding(Long qnaId, String text) {
        // 1. 기존 임베딩 조회
        Embed oldEmbed = embedRepository.findByQnaId(qnaId).orElse(null);
        String oldEmbedKey = oldEmbed != null ? oldEmbed.getEmbedKey() : null;

        // 2. 새 임베딩 생성
        embedQna(text, qnaId);

        // 3. 기존 임베딩 삭제 (best-effort)
        if (oldEmbedKey != null) {
            boolean deleted = embeddingStoreManager.deleteDocuments(oldEmbedKey);
            if (deleted) {
                embedRepository.delete(oldEmbed);
            }
        }
    }
    /**
     * 텍스트를 TokenTextSplitter를 사용해 Document 리스트로 분할합니다.
     */
    private List<Document> splitText(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        Document document = new Document(text);
        return tokenTextSplitter.split(document).stream()
                .filter(doc -> doc.getText() != null && !doc.getText().isBlank())
                .toList();
    }
}
