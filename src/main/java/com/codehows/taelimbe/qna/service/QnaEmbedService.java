package com.codehows.taelimbe.qna.service;

import com.codehows.taelimbe.ai.embedding.entity.Embed;
import com.codehows.taelimbe.ai.embedding.repository.EmbedRepository;
import com.codehows.taelimbe.ai.embedding.service.EmbeddingService;
import com.codehows.taelimbe.ai.embedding.service.EmbeddingStoreManager;
import com.codehows.taelimbe.qna.entity.Qna;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class QnaEmbedService {

    private final EmbeddingService embeddingService;
    private final EmbedRepository embedRepository;
    private final QnaEmbeddingFailService qnaEmbeddingFailService;
    private final EmbeddingStoreManager embeddingStoreManager;
    private final QnaService qnaService;

    @Transactional
    public void apply(Long qnaId, String answer) {
        Qna qna = qnaService.getQnaById(qnaId);

        qna.requestApply(answer);

        try {
            embeddingService.replaceQnaEmbedding(qnaId, answer);
            qna.applySuccess();
        } catch (Exception e) {
            qnaEmbeddingFailService.markFail(qnaId, answer);
            throw e;
        }
    }

    // 챗봇 답변 철회
    @Transactional
    public void deleteAppliedAnswer(Long qnaId) {
        Qna qna = qnaService.getQnaById(qnaId);

        // 1. appliedAnswer 삭제
        qna.deleteAppliedAnswer();

        // 2. Embed 조회
        Embed embed = embedRepository.findByQnaId(qnaId).orElse(null);

        if (embed != null) {
            boolean deleted =
                    embeddingStoreManager.deleteDocuments(embed.getEmbedKey());

            if (!deleted) {
                throw new IllegalStateException(
                        "Vector store delete failed. Abort embed delete. qnaId=" + qnaId
                );
            }

            // 3. Embed row 삭제
            embedRepository.delete(embed);
        }
    }
}
