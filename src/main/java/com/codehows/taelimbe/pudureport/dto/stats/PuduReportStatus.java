package com.codehows.taelimbe.pudureport.dto.stats;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

public enum PuduReportStatus {
    ETC_0(0, "기타"),
    ETC_1(1, "기타"),
    PAUSED(2, "일시정지"),
    ABORTED(3, "중단"),
    COMPLETED(4, "정상 완료"),
    EXCEPTION(5, "예외"),
    CANCELLED(6, "취소");

    public final int code;
    public final String label;

    PuduReportStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    private static final Map<Integer, String> LABEL_MAP =
            Arrays.stream(values()).collect(Collectors.toMap(s -> s.code, s -> s.label));

    public static String labelOf(int code) {
        return LABEL_MAP.getOrDefault(code, "기타");
    }
}
