package com.codehows.taelimbe.qna.controller;

import com.codehows.taelimbe.ai.embedding.constant.QnaStatus;
import com.codehows.taelimbe.qna.constant.QnaViewType;
import com.codehows.taelimbe.qna.dto.QnaRequest;
import com.codehows.taelimbe.qna.dto.QnaResponse;
import com.codehows.taelimbe.qna.dto.UpdateAnswerRequest;
import com.codehows.taelimbe.qna.service.QnaService;
import com.codehows.taelimbe.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/qna")
public class QnaController {

    private final QnaService qnaService;

    @GetMapping
    public Page<QnaResponse> list(
            @RequestParam(defaultValue = "ALL") QnaViewType viewType,
            @RequestParam(required = false) String status,
            Pageable pageable,
            Authentication authentication
    ) {
        UserPrincipal user = (UserPrincipal) authentication.getPrincipal();

        // status 문자열을 QnaStatus enum으로 변환
        // "NOT_APPLIED" → FAILED로 매핑 (서비스에서 NOT_APPLIED 쿼리 분기)
        QnaStatus qnaStatus = null;
        if ("APPLIED".equals(status)) {
            qnaStatus = QnaStatus.APPLIED;
        } else if ("NOT_APPLIED".equals(status)) {
            qnaStatus = QnaStatus.FAILED;
        }

        return qnaService.findByView(viewType, qnaStatus, user, pageable).map(QnaResponse::from);
    }

    @DeleteMapping("/{qnaId}")
    public ResponseEntity<Void> deleteQna(
            @PathVariable Long qnaId,
            @RequestParam(required = false, defaultValue = "false") boolean force,
            Authentication authentication) {
        UserPrincipal user = (UserPrincipal) authentication.getPrincipal();

        if (force) {
            // ADMIN만 가능, 하드 삭제
            log.info("QnA 완전 삭제: qnaId={}", qnaId);
            qnaService.hardDelete(qnaId);
        } else {
            // USER는 본인 질문만, ADMIN은 모든 질문 소프트 삭제
            log.info("QnA 삭제 요청: qnaId={}, userId={}", qnaId, user.userId());
            if (user.isAdmin()) {
                qnaService.deleteQuestion(qnaId);
            } else {
                qnaService.deleteQuestionByUser(qnaId, user.userId());
            }
        }

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{qnaId}/answer")
    public ResponseEntity<Void> saveDisplayAnswer(
            @PathVariable Long qnaId,
            @Valid @RequestBody UpdateAnswerRequest request) {
        log.info("QnA 답변 저장: qnaId={}", qnaId);
        qnaService.updateDisplayAnswer(qnaId, request.getAnswer());
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{qnaId}/answer")
    public ResponseEntity<Void> updateDisplayAnswer(
            @PathVariable Long qnaId,
            @Valid @RequestBody UpdateAnswerRequest request) {
        log.info("QnA 답변 수정: qnaId={}", qnaId);
        qnaService.updateDisplayAnswer(qnaId, request.getAnswer());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{qnaId}/answer")
    public ResponseEntity<Void> deleteDisplayAnswer(@PathVariable Long qnaId) {
        log.info("QnA 답변 삭제: qnaId={}", qnaId);
        qnaService.clearDisplayAnswer(qnaId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{qnaId}/restore")
    public ResponseEntity<Void> restoreQna(@PathVariable Long qnaId) {
        log.info("QnA 복원: qnaId={}", qnaId);
        qnaService.restore(qnaId);
        return ResponseEntity.ok().build();
    }


    @PostMapping
    public ResponseEntity<Long> createQuestion(
            @Valid @RequestBody QnaRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        Long qnaId = qnaService.createQuestion(
                request.getTitle(),
                request.getQuestionText(),
                principal.userId()
        );
        log.info("QnA 질문 생성: qnaId={}, userId={}", qnaId, principal.userId());
        return ResponseEntity.ok(qnaId);
    }

    @PutMapping("/{qnaId}")
    public ResponseEntity<Void> updateQuestion(
            @PathVariable Long qnaId,
            @Valid @RequestBody QnaRequest request,
            Authentication authentication
    ) {
        UserPrincipal user = (UserPrincipal) authentication.getPrincipal();
        qnaService.updateQuestionByUser(qnaId, request.getTitle(), request.getQuestionText(), user.userId());
        return ResponseEntity.ok().build();
    }
}
