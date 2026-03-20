package com.codehows.taelimbe.store.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class StoreUpdateRequest {

    @NotNull
    private Long shopId;

    @Size(max = 20)
    private String shopName;

    private Long industryId;  // null 허용 (업종 해제)
}
