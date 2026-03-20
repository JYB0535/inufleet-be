package com.codehows.taelimbe.pudureport.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class RemarkUpdateRequest {
    @NotNull(message = "특이사항은 필수 입력 값입니다.")
    @Size(max = 500, message = "특이사항은 500자 이내로 입력해주세요.")
    private String remark;
}
