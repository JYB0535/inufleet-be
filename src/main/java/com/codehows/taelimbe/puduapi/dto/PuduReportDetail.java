package com.codehows.taelimbe.puduapi.dto;

import java.time.LocalDateTime;

public record PuduReportDetail(
        int status,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Float cleanTime,
        Float taskArea,
        Float cleanArea,
        int mode,
        long costBattery,
        long costWater,
        String mapName,
        String mapUrl
) {}
