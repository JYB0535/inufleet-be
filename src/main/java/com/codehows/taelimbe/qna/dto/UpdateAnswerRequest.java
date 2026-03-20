package com.codehows.taelimbe.qna.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateAnswerRequest {
    @NotBlank(message = "답변 내용은 필수 입력 값입니다.")
    private String answer;
}
