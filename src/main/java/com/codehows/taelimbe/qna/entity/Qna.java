package com.codehows.taelimbe.qna.entity;

import com.codehows.taelimbe.ai.embedding.constant.QnaStatus;
import com.codehows.taelimbe.common.entity.BaseEntity;
import com.codehows.taelimbe.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@Table(name = "qna",
        indexes = {
                @Index(name = "idx_qna_user_id", columnList = "user_id"),
                @Index(name = "idx_qna_deleted_at", columnList = "deletedAt")
        })
public class Qna extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 50, nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String questionText;

    @Column(columnDefinition = "TEXT")
    private String appliedAnswer;

    @Column(columnDefinition = "TEXT")
    private String displayAnswer;

    @Column(columnDefinition = "TEXT")
    private String editingAnswer;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private QnaStatus status;

    @Column(nullable = false)
    private boolean resolved;

    @Column
    private LocalDateTime deletedAt;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;



    public static Qna create(String title, String questionText, User user) {
        return Qna.builder()
                .title(title)
                .questionText(questionText)
                .resolved(false)
                .user(user)
                .build();
    }




    // 임베딩 요청
    public void requestApply(String answer) {
        this.editingAnswer = answer;
        this.status = QnaStatus.FAILED;
    }

    // QnA 적용 성공
    public void applySuccess() {
        this.appliedAnswer = this.editingAnswer;
        this.editingAnswer = null;
        this.status = QnaStatus.APPLIED;
    }

    // QnA 적용 실패
    public void applyFail(String answer) {
        this.status = QnaStatus.FAILED;
        this.editingAnswer = answer;
    }

    public void updateDisplayAnswer(String answer) {
        this.displayAnswer = answer;
        this.resolved = (answer != null);
    }

    public void clearDisplayAnswer() {
        this.displayAnswer = null;
        this.resolved = false;
    }

    public void deleteAppliedAnswer() {
        this.appliedAnswer = null;
        this.status = null;
    }

    public void markDeleted() {
        this.deletedAt = LocalDateTime.now();
    }

    public void restore() {
        this.deletedAt = null;
    }

    public void updateQuestion(String title, String questionText) {
        this.title = title;
        this.questionText = questionText;
    }

}
