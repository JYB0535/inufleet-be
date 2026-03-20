package com.codehows.taelimbe.ai.embedding.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 임베딩 생성을 위한 요청 데이터 전송 객체(DTO)입니다.
 * 임베딩을 생성할 텍스트 데이터를 캡슐화합니다.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class EmbeddingRequest {
    @NotBlank
    private String text;
}
