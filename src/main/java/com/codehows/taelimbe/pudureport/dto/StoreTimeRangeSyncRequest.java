package com.codehows.taelimbe.pudureport.dto;

import lombok.*;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoreTimeRangeSyncRequest {

    private Long storeId;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    @Builder.Default
    private Integer timezoneOffset = 0;

    @Builder.Default
    private int offset = 0;
}
