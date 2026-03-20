package com.codehows.taelimbe.ai.report.entity;

import com.codehows.taelimbe.common.entity.BaseEntity;
import com.codehows.taelimbe.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "ai_report",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_aireport_conversation_id",
                        columnNames = {"conversation_id"})
        },
        indexes = {
                @Index(name = "idx_aireport_user_id", columnList = "user_id")
        })
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Builder
public class AiReport extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ai_report_id")
    private Long aiReportId;

    @Column(name = "conversation_id", length = 100)
    private String conversationId;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "raw_message")
    private String rawMessage;

    @Column(name = "raw_report", columnDefinition = "TEXT")
    private String rawReport;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;
}
