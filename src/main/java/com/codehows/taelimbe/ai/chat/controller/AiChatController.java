package com.codehows.taelimbe.ai.chat.controller;

import com.codehows.taelimbe.ai.chat.dto.AiChatResponse;
import com.codehows.taelimbe.ai.chat.dto.ChatPromptRequest;
import com.codehows.taelimbe.ai.chat.service.AiChatService;
import com.codehows.taelimbe.ai.chat.service.ChatAgentService;
import com.codehows.taelimbe.common.service.SseService;
import com.codehows.taelimbe.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;

/**
 * AI 채팅 관련 API를 제공하는 컨트롤러입니다.
 * 기존 AgentController와 AiChatController를 통합했습니다.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/ai/chats")
public class AiChatController {

    private final ChatAgentService chatAgentService;
    private final AiChatService aiChatService;
    private final SseService sseService;

    // SSE 연결, AI 응답 받아옴
    @PostMapping("/messages")
    public SseEmitter chat(@Valid @RequestBody ChatPromptRequest req, Authentication authentication) {

        UserPrincipal user = (UserPrincipal) authentication.getPrincipal();

        String conversationId = req.getConversationId();
        if (conversationId == null || conversationId.isBlank()) {
            conversationId = UUID.randomUUID().toString();
        }

        SseEmitter emitter = sseService.createEmitter(conversationId);

        chatAgentService.process(conversationId, req.getMessage(), user.userId());
        return emitter;
    }

    // 사용자의 대화 목록 조회 (사이드바에서 사용)
    @GetMapping
    public ResponseEntity<List<AiChatResponse>> getChatHistory(Authentication authentication) {
        List<AiChatResponse> chatList = aiChatService.findUserConversations(authentication);
        return ResponseEntity.ok(chatList);
    }

    // 특정 대화의 메시지 목록 조회 (소유권 검증 포함)
    @GetMapping("/{conversationId}/messages")
    public ResponseEntity<List<AiChatResponse>> getConversationMessages(
            @PathVariable String conversationId,
            Authentication authentication) {
        UserPrincipal user = (UserPrincipal) authentication.getPrincipal();
        List<AiChatResponse> messages = aiChatService.findChatHistory(conversationId, user.userId());
        return ResponseEntity.ok(messages);
    }

}
