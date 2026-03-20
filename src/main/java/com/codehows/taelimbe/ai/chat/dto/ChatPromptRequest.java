package com.codehows.taelimbe.ai.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 채팅 프롬프트 요청을 위한 데이터 전송 객체(DTO)입니다.
 * 클라이언트로부터 AI 에이전트에게 전달될 메시지와 대화 ID를 캡슐화합니다.
 */
@Getter
@Setter
@NoArgsConstructor
public class ChatPromptRequest {
    @NotBlank
    @Size(max = 5000)
    private String message;

    private String conversationId;
}
