package com.codehows.taelimbe.robot.constant;

import java.util.List;

public enum ProductCode {
    CC1(true),
    MT1(true),
    PuduT300(false),
    PuduSH1(false);

    private final boolean cleanbot;

    ProductCode(boolean cleanbot) {
        this.cleanbot = cleanbot;
    }

    public boolean isCleanbot() {
        return cleanbot;
    }

    public static final List<ProductCode> DASHBOARD_CODES = List.of(CC1, MT1);

    /** API 문자열 → enum 변환 (알 수 없는 값이면 null) */
    public static ProductCode fromApiString(String code) {
        if (code == null) return null;
        try {
            return ProductCode.valueOf(code);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
