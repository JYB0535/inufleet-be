package com.codehows.taelimbe.qna.dto;

import com.codehows.taelimbe.ai.embedding.constant.QnaStatus;
import com.codehows.taelimbe.qna.entity.Qna;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class QnaResponse {

    private Long id;

    private String title;
    private String questionText;

    private String appliedAnswer;
    private String displayAnswer;
    private String editingAnswer;

    private QnaStatus status;
    private boolean resolved;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;

    public static QnaResponse from(Qna qna) {
        return QnaResponse.builder()
                .id(qna.getId())
                .title(qna.getTitle())
                .questionText(qna.getQuestionText())
                .appliedAnswer(qna.getAppliedAnswer())
                .displayAnswer(qna.getDisplayAnswer())
                .editingAnswer(qna.getEditingAnswer())
                .status(qna.getStatus())
                .resolved(qna.isResolved())
                .createdAt(qna.getCreatedAt())
                .updatedAt(qna.getUpdatedAt())
                .deletedAt(qna.getDeletedAt())
                .build();
    }
}
