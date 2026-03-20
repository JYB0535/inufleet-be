package com.codehows.taelimbe.pudureport.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum ReportSortKey {
    SN("sn"),
    STORE_ID("storeId"),
    MAP_NAME("mapName"),
    START_TIME("startTime");

    private final String value;

    ReportSortKey(String value) { this.value = value; }

    @JsonValue
    public String getValue() { return value; }

    @JsonCreator
    public static ReportSortKey from(String v) {
        if (v == null) return START_TIME;
        for (ReportSortKey k : values()) {
            if (k.value.equalsIgnoreCase(v)) return k;
        }
        return START_TIME;
    }
}
