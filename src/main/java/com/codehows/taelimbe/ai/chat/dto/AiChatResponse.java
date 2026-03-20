package com.codehows.taelimbe.ai.chat.dto;

import com.codehows.taelimbe.ai.chat.constant.SenderType;
import com.codehows.taelimbe.ai.chat.entity.AiChat;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Builder
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class AiChatResponse {

    private Long aiChatId;
    private String conversationId;
    private SenderType senderType;
    private String rawMessage;
    private LocalDateTime createdAt;
    private Long messageIndex;
    private Long userId;
    private String userName;
    private List<Map<String, Object>> sources;


    public static AiChatResponse from(AiChat aiChat, ObjectMapper objectMapper) {
        List<Map<String, Object>> sources = null;
        String json = aiChat.getSourcesJson();
        if (json != null && !json.isBlank()) {
            try {
                sources = objectMapper.readValue(json, new TypeReference<>() {});
            } catch (Exception ignored) {}
        }
        return AiChatResponse.builder()
                .aiChatId(aiChat.getAiChatId())
                .conversationId(aiChat.getConversationId())
                .senderType(aiChat.getSenderType())
                .rawMessage(aiChat.getRawMessage())
                .createdAt(aiChat.getCreatedAt())
                .messageIndex(aiChat.getMessageIndex())
                .userId(aiChat.getUser() != null ? aiChat.getUser().getId() : null)
                .userName(aiChat.getUser() != null ? aiChat.getUser().getName() : null)
                .sources(sources)
                .build();
    }
}
