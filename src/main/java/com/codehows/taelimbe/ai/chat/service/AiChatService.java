package com.codehows.taelimbe.ai.chat.service;

import com.codehows.taelimbe.ai.chat.constant.SenderType;
import com.codehows.taelimbe.ai.chat.dto.AiChatResponse;
import com.codehows.taelimbe.ai.chat.entity.AiChat;
import com.codehows.taelimbe.ai.chat.repository.AiChatRepository;
import com.codehows.taelimbe.user.entity.User;
import com.codehows.taelimbe.user.repository.UserRepository;
import com.codehows.taelimbe.auth.security.UserPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class AiChatService {

    private final AiChatRepository aiChatRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<AiChatResponse> findChatHistory(String conversationId, Long userId) {
        List<AiChat> messages = aiChatRepository.findByConversationIdOrderByMessageIndex(conversationId);

        // 소유권 검증: 대화의 첫 메시지 userId와 요청자 비교
        if (!messages.isEmpty()) {
            Long ownerUserId = messages.getFirst().getUser().getId();
            if (!ownerUserId.equals(userId)) {
                throw new SecurityException("해당 대화에 접근 권한이 없습니다.");
            }
        }

        return messages.stream()
                .map(chat -> AiChatResponse.from(chat, objectMapper))
                .collect(Collectors.toList());
    }

    // 사용자의 대화 목록 조회 각 대화의 첫 번째 메시지를 대화 제목으로 사용
    // N+1 해소: 단일 쿼리로 각 conversation의 첫 번째 USER 메시지만 조회
    @Transactional(readOnly = true)
    public List<AiChatResponse> findUserConversations(Authentication authentication) {
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        Long userId = principal.userId();

        List<AiChat> firstMessages = aiChatRepository.findFirstUserMessagePerConversation(userId);

        if (firstMessages == null || firstMessages.isEmpty()) {
            return Collections.emptyList();
        }

        return firstMessages.stream()
                .map(chat -> AiChatResponse.from(chat, objectMapper))
                .collect(Collectors.toList());
    }

    public void saveUserMessage(String conversationId, Long userId, String message) {
        saveMessage(conversationId, userId, message, SenderType.USER, null);
    }

    public void saveAiMessage(String conversationId, Long userId, String message,
                              List<Map<String, Object>> sources) {
        String sourcesJson = null;
        if (sources != null && !sources.isEmpty()) {
            try { sourcesJson = objectMapper.writeValueAsString(sources); }
            catch (Exception ignored) {}
        }
        saveMessage(conversationId, userId, message, SenderType.AI, sourcesJson);
    }

    private void saveMessage(String conversationId, Long userId, String message,
                             SenderType senderType, String sourcesJson) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: userId=" + userId));

        Long maxIdx = aiChatRepository.findMaxMessageIndexByConversationId(conversationId);
        long nextIdx = (maxIdx != null ? maxIdx : -1) + 1;

        AiChat chat = AiChat.builder()
                .conversationId(conversationId)
                .senderType(senderType)
                .rawMessage(message)
                .sourcesJson(sourcesJson)
                .messageIndex(nextIdx)
                .user(user)
                .build();

        aiChatRepository.save(chat);
    }
}
