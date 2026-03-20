package com.codehows.taelimbe.pudureport.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Getter
@NoArgsConstructor
public class ReportSearchRequest {

    private int page = 0;
    private int size = 15;
    private Long storeId;
    private String sn;

    @NotNull(message = "startDate는 필수입니다")
    private LocalDate startDate;

    @NotNull(message = "endDate는 필수입니다")
    private LocalDate endDate;

    private ReportSortKey sortKey = ReportSortKey.START_TIME;
    private String sortOrder = "desc";
}
