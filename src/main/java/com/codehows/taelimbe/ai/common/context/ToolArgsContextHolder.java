package com.codehows.taelimbe.ai.common.context;

import java.util.concurrent.ConcurrentHashMap;

public class ToolArgsContextHolder {
    private static final ConcurrentHashMap<String, ConcurrentHashMap<String, String>> STORE = new ConcurrentHashMap<>();
    private static final ThreadLocal<String> CURRENT_ID = new ThreadLocal<>();

    public static void bind(String contextId) {
        CURRENT_ID.set(contextId);
        STORE.computeIfAbsent(contextId, k -> new ConcurrentHashMap<>());
    }

    public static String getCurrentId() {
        return CURRENT_ID.get();
    }

    public static void setToolArgs(String key, String value) {
        String id = CURRENT_ID.get();
        if (id != null) {
            ConcurrentHashMap<String, String> map = STORE.computeIfAbsent(id, k -> new ConcurrentHashMap<>());
            if (value != null) {
                map.put(key, value);
            } else {
                map.remove(key);
            }
        }
    }

    public static String getToolArgs(String key) {
        String id = CURRENT_ID.get();
        if (id == null) return null;
        var map = STORE.get(id);
        return map != null ? map.get(key) : null;
    }

    public static boolean getBooleanArg(String key) {
        return Boolean.parseBoolean(getToolArgs(key));
    }

    public static Long getLongArg(String key) {
        String val = getToolArgs(key);
        return val != null ? Long.valueOf(val) : null;
    }

    public static void clear(String contextId) {
        STORE.remove(contextId);
        if (contextId.equals(CURRENT_ID.get())) {
            CURRENT_ID.remove();
        }
    }

    public static void clear() {
        String id = CURRENT_ID.get();
        if (id != null) {
            STORE.remove(id);
            CURRENT_ID.remove();
        }
    }

    /**
     * 현재 스레드의 CURRENT_ID ThreadLocal만 제거합니다 (STORE는 유지).
     * 스레드 풀 재사용 환경에서 TaskDecorator의 finally 블록에서 호출합니다.
     */
    public static void removeCurrentId() {
        CURRENT_ID.remove();
    }
}
