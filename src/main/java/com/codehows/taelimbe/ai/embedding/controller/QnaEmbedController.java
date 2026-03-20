package com.codehows.taelimbe.ai.embedding.controller;

import com.codehows.taelimbe.qna.dto.UpdateAnswerRequest;
import com.codehows.taelimbe.qna.service.QnaEmbedService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/qna")
public class QnaEmbedController {

    private final QnaEmbedService qnaEmbedService;

    // qna 임베딩
    @PostMapping("/{qnaId}/embedding")
    public ResponseEntity<Void> apply(
            @PathVariable Long qnaId,
            @RequestBody UpdateAnswerRequest request
    ) {
        qnaEmbedService.apply(qnaId, request.getAnswer());
        return ResponseEntity.ok().build();
    }

    // 챗봇 답변 삭제
    @DeleteMapping("/{qnaId}/embedding")
    public ResponseEntity<Void> deleteAppliedAnswer(
            @PathVariable Long qnaId
    ) {
        qnaEmbedService.deleteAppliedAnswer(qnaId);
        return ResponseEntity.noContent().build();
    }
}
