package com.codehows.taelimbe.ai.common.context;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ToolArgsContextHolder 단위 테스트")
class ToolArgsContextHolderTest {

    @AfterEach
    void tearDown() {
        ToolArgsContextHolder.clear();
    }

    // ── 생명주기 ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("생명주기: bind → setToolArgs → getToolArgs → clear")
    void testLifecycle() {
        String contextId = "conv-lifecycle-001";

        ToolArgsContextHolder.bind(contextId);
        assertThat(ToolArgsContextHolder.getCurrentId()).isEqualTo(contextId);

        ToolArgsContextHolder.setToolArgs("startDate", "2025-01-01");
        ToolArgsContextHolder.setToolArgs("endDate", "2025-01-31");

        assertThat(ToolArgsContextHolder.getToolArgs("startDate")).isEqualTo("2025-01-01");
        assertThat(ToolArgsContextHolder.getToolArgs("endDate")).isEqualTo("2025-01-31");

        ToolArgsContextHolder.clear(contextId);
        assertThat(ToolArgsContextHolder.getCurrentId()).isNull();
        assertThat(ToolArgsContextHolder.getToolArgs("startDate")).isNull();
        assertThat(ToolArgsContextHolder.getToolArgs("endDate")).isNull();
    }

    @Test
    @DisplayName("미바인딩 상태: getToolArgs → null 반환")
    void testGetToolArgsWhenUnbound() {
        assertThat(ToolArgsContextHolder.getToolArgs("anyKey")).isNull();
        assertThat(ToolArgsContextHolder.getCurrentId()).isNull();
    }

    @Test
    @DisplayName("미바인딩 상태: setToolArgs → 아무 동작 없음 (NPE 없음)")
    void testSetToolArgsWhenUnbound() {
        ToolArgsContextHolder.setToolArgs("key", "value");
        assertThat(ToolArgsContextHolder.getToolArgs("key")).isNull();
    }

    @Test
    @DisplayName("null value 설정 시 해당 키 제거")
    void testNullValueRemovesKey() {
        String contextId = "conv-null-001";
        ToolArgsContextHolder.bind(contextId);
        ToolArgsContextHolder.setToolArgs("key", "value");
        assertThat(ToolArgsContextHolder.getToolArgs("key")).isEqualTo("value");

        ToolArgsContextHolder.setToolArgs("key", null);
        assertThat(ToolArgsContextHolder.getToolArgs("key")).isNull();

        ToolArgsContextHolder.clear(contextId);
    }

    // ── 타입 변환 ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getBooleanArg: true/false 파싱, 미존재 키 → false")
    void testGetBooleanArg() {
        String contextId = "conv-bool-001";
        ToolArgsContextHolder.bind(contextId);

        ToolArgsContextHolder.setToolArgs("isAdmin", "true");
        assertThat(ToolArgsContextHolder.getBooleanArg("isAdmin")).isTrue();

        ToolArgsContextHolder.setToolArgs("isAdmin", "false");
        assertThat(ToolArgsContextHolder.getBooleanArg("isAdmin")).isFalse();

        assertThat(ToolArgsContextHolder.getBooleanArg("notExist")).isFalse();

        ToolArgsContextHolder.clear(contextId);
    }

    @Test
    @DisplayName("getLongArg: Long 파싱, 미존재 키 → null")
    void testGetLongArg() {
        String contextId = "conv-long-001";
        ToolArgsContextHolder.bind(contextId);

        ToolArgsContextHolder.setToolArgs("storeId", "42");
        assertThat(ToolArgsContextHolder.getLongArg("storeId")).isEqualTo(42L);

        ToolArgsContextHolder.setToolArgs("bigId", "9999999999");
        assertThat(ToolArgsContextHolder.getLongArg("bigId")).isEqualTo(9999999999L);

        assertThat(ToolArgsContextHolder.getLongArg("notExist")).isNull();

        ToolArgsContextHolder.clear(contextId);
    }

    // ── clear 변형 ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("clear(contextId): 특정 ID 정리 + ThreadLocal 해제")
    void testClearByContextId() {
        String contextId = "conv-clear-001";
        ToolArgsContextHolder.bind(contextId);
        ToolArgsContextHolder.setToolArgs("key", "value");

        ToolArgsContextHolder.clear(contextId);

        assertThat(ToolArgsContextHolder.getCurrentId()).isNull();
        assertThat(ToolArgsContextHolder.getToolArgs("key")).isNull();
    }

    @Test
    @DisplayName("clear(): 현재 스레드의 컨텍스트 정리")
    void testClearByCurrentThread() {
        String contextId = "conv-clear-002";
        ToolArgsContextHolder.bind(contextId);
        ToolArgsContextHolder.setToolArgs("key", "value");

        ToolArgsContextHolder.clear();

        assertThat(ToolArgsContextHolder.getCurrentId()).isNull();
        assertThat(ToolArgsContextHolder.getToolArgs("key")).isNull();
    }

    @Test
    @DisplayName("removeCurrentId(): ThreadLocal만 해제, STORE 유지 후 re-bind 시 접근 가능")
    void testRemoveCurrentId() {
        String contextId = "conv-remove-001";
        ToolArgsContextHolder.bind(contextId);
        ToolArgsContextHolder.setToolArgs("persist", "value");

        ToolArgsContextHolder.removeCurrentId();

        assertThat(ToolArgsContextHolder.getCurrentId()).isNull();
        ToolArgsContextHolder.bind(contextId);
        assertThat(ToolArgsContextHolder.getToolArgs("persist")).isEqualTo("value");

        ToolArgsContextHolder.clear(contextId);
    }

    @Test
    @DisplayName("re-bind(동일 contextId): 기존 데이터 유지")
    void testRebindPreservesData() {
        String contextId = "conv-rebind-001";
        ToolArgsContextHolder.bind(contextId);
        ToolArgsContextHolder.setToolArgs("storeId", "10");

        ToolArgsContextHolder.bind(contextId);

        assertThat(ToolArgsContextHolder.getToolArgs("storeId")).isEqualTo("10");
        ToolArgsContextHolder.clear(contextId);
    }

    // ── 동시성 ────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("동시성: 10개 스레드 conversationId 기반 데이터 격리 검증")
    @Timeout(10)
    void testConcurrentIsolation() throws Exception {
        int threadCount = 10;
        CyclicBarrier barrier = new CyclicBarrier(threadCount);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        AtomicInteger crossContaminationCount = new AtomicInteger(0);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            final String conversationId = "concurrent-conv-" + i;
            final String expectedValue = "exclusive-value-" + i;
            final int index = i;

            Future<Boolean> future = executor.submit(() -> {
                try {
                    ToolArgsContextHolder.bind(conversationId);
                    ToolArgsContextHolder.setToolArgs("threadData", expectedValue);
                    ToolArgsContextHolder.setToolArgs("storeId", String.valueOf(index * 100));

                    barrier.await(5, TimeUnit.SECONDS);

                    String actual = ToolArgsContextHolder.getToolArgs("threadData");
                    boolean isolated = expectedValue.equals(actual);

                    if (!isolated) {
                        crossContaminationCount.incrementAndGet();
                    }

                    return isolated;
                } finally {
                    ToolArgsContextHolder.clear(conversationId);
                }
            });
            futures.add(future);
        }

        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);

        assertThat(crossContaminationCount.get())
            .as("동시 요청 간 데이터 혼입 건수")
            .isEqualTo(0);

        for (Future<Boolean> f : futures) {
            assertThat(f.get()).isTrue();
        }
    }

    @Test
    @DisplayName("동시성: 서로 다른 conversationId 스코프 완전 분리")
    @Timeout(5)
    void testMultipleConversationScopeIsolation() throws Exception {
        String convA = "conv-A";
        String convB = "conv-B";
        CountDownLatch latch = new CountDownLatch(2);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        Future<String> futureA = executor.submit(() -> {
            ToolArgsContextHolder.bind(convA);
            ToolArgsContextHolder.setToolArgs("scope", "ALL");
            latch.countDown();
            latch.await();
            String scope = ToolArgsContextHolder.getToolArgs("scope");
            ToolArgsContextHolder.clear(convA);
            return scope;
        });

        Future<String> futureB = executor.submit(() -> {
            ToolArgsContextHolder.bind(convB);
            ToolArgsContextHolder.setToolArgs("scope", "STORE");
            latch.countDown();
            latch.await();
            String scope = ToolArgsContextHolder.getToolArgs("scope");
            ToolArgsContextHolder.clear(convB);
            return scope;
        });

        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        assertThat(futureA.get()).isEqualTo("ALL");
        assertThat(futureB.get()).isEqualTo("STORE");
    }
}
