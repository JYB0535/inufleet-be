package com.codehows.taelimbe.ai.chat.entity;

import com.codehows.taelimbe.ai.chat.constant.SenderType;
import com.codehows.taelimbe.common.entity.BaseEntity;
import com.codehows.taelimbe.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "ai_chat",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_aichat_conv_msgidx",
                        columnNames = {"conversation_id", "message_index"})
        },
        indexes = {
                @Index(name = "idx_aichat_user_id", columnList = "user_id")
        })
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Builder
public class AiChat extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ai_chat_id")
    private Long aiChatId;

    @Column(name = "conversation_id", length = 100, nullable = false)
    private String conversationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender_type", nullable = false)
    private SenderType senderType;

    @Column(name = "raw_message", columnDefinition = "TEXT", nullable = false)
    private String rawMessage;

    @Column(name = "sources", columnDefinition = "TEXT")
    private String sourcesJson;   // JSON 직렬화된 List<Map<String,Object>>, USER 메시지는 null

    @Column(name = "message_index", nullable = false)
    private Long messageIndex;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

}
