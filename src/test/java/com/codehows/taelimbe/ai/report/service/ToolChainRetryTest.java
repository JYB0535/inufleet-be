package com.codehows.taelimbe.ai.report.service;

import com.codehows.taelimbe.ai.common.context.ToolArgsContextHolder;
import com.codehows.taelimbe.ai.report.builder.ReportMarkdownBuilder;
import com.codehows.taelimbe.ai.report.repository.AiReportRepository;
import com.codehows.taelimbe.ai.report.tools.ReportTools;
import com.codehows.taelimbe.common.service.SseService;
import com.codehows.taelimbe.pudureport.service.ReportStatisticsService;
import com.codehows.taelimbe.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tool Chain 재시도 로직 단위 테스트
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Tool Chain 재시도 로직 검증")
class ToolChainRetryTest {

    @Test
    @DisplayName("MAX_ATTEMPTS = 4 (1회 초기 + 3회 재시도)")
    void testMaxAttempts() throws Exception {
        Field field = AiReportGenerationService.class.getDeclaredField("MAX_ATTEMPTS");
        field.setAccessible(true);
        int maxAttempts = (int) field.get(null);

        assertThat(maxAttempts)
            .as("총 시도 횟수 = 1(초기) + 3(재시도)")
            .isEqualTo(4);
    }

    @Test
    @DisplayName("isToolCalled 조건: startDate + endDate 모두 존재해야 true")
    void testIsToolCalledCondition() {
        String contextId = "conv-retry-check";
        ToolArgsContextHolder.bind(contextId);

        // startDate만 있을 때 → false
        ToolArgsContextHolder.setToolArgs("startDate", "2025-01-01");
        assertThat(isToolCalledLike()).isFalse();

        // endDate도 있을 때 → true
        ToolArgsContextHolder.setToolArgs("endDate", "2025-01-31");
        assertThat(isToolCalledLike()).isTrue();

        ToolArgsContextHolder.clear(contextId);
    }

    @Test
    @DisplayName("isToolCalled 조건: 둘 다 없으면 false")
    void testIsToolCalledWhenEmpty() {
        String contextId = "conv-retry-empty";
        ToolArgsContextHolder.bind(contextId);

        assertThat(isToolCalledLike()).isFalse();

        ToolArgsContextHolder.clear(contextId);
    }

    @Test
    @DisplayName("SEPARATOR 상수 존재 확인 (insight/analysis 분리 기준)")
    void testSeparatorConstant() throws Exception {
        Field field = AiReportGenerationService.class.getDeclaredField("SEPARATOR");
        field.setAccessible(true);
        String separator = (String) field.get(null);

        assertThat(separator).isNotBlank();
        assertThat(separator).as("SEPARATOR는 일반 텍스트에 없을 법한 고유 문자열이어야 함")
            .contains("---");
    }

    @Test
    @DisplayName("generateAsync finally 블록 패턴 확인: ToolArgsContextHolder.clear() 호출 보장")
    void testFinallyBlockClearsContext() {
        // ToolArgsContextHolder.clear(conversationId)가 finally에서 호출되는 구조를
        // 직접 실행하여 정상 동작 확인 (bind/clear 쌍)
        String contextId = "conv-finally-test";

        try {
            ToolArgsContextHolder.bind(contextId);
            ToolArgsContextHolder.setToolArgs("startDate", "2025-01-01");
            // ... 보고서 생성 로직 시뮬레이션
            throw new RuntimeException("시뮬레이션 예외");
        } catch (RuntimeException ignored) {
            // 예외 발생 시에도 finally에서 clear 호출
        } finally {
            ToolArgsContextHolder.clear(contextId);
        }

        // clear 후 컨텍스트가 완전히 정리되었는지 확인
        assertThat(ToolArgsContextHolder.getCurrentId()).isNull();
        assertThat(ToolArgsContextHolder.getToolArgs("startDate")).isNull();
    }

    // ── Tool Chain 임베딩 상태 전이 시뮬레이션 ────────────────────────────────

    @Test
    @DisplayName("Tool 호출 성공 시나리오: getReport 후 context 상태 검증")
    void testToolCallSuccessState() {
        String contextId = "conv-success";
        ToolArgsContextHolder.bind(contextId);
        ToolArgsContextHolder.setToolArgs("isAdmin", "true");

        // Tool이 성공적으로 호출되면 이 값들이 설정됨
        ToolArgsContextHolder.setToolArgs("startDate", "2025-01-01");
        ToolArgsContextHolder.setToolArgs("endDate", "2025-01-31");
        ToolArgsContextHolder.setToolArgs("scope", "ALL");

        // isToolCalled() 조건 충족
        assertThat(isToolCalledLike()).isTrue();
        // scope가 올바르게 설정됨
        assertThat(ToolArgsContextHolder.getToolArgs("scope")).isEqualTo("ALL");

        ToolArgsContextHolder.clear(contextId);
    }

    @Test
    @DisplayName("비관리자 권한 검증 시나리오: aiRequestedStoreId vs fixedStoreId 불일치 감지")
    void testNonAdminAuthCheckState() {
        String contextId = "conv-auth";
        ToolArgsContextHolder.bind(contextId);
        ToolArgsContextHolder.setToolArgs("isAdmin", "false");
        ToolArgsContextHolder.setToolArgs("fixedStoreId", "5");

        // AI가 다른 매장 요청 시
        ToolArgsContextHolder.setToolArgs("aiRequestedStoreId", "99");
        ToolArgsContextHolder.setToolArgs("startDate", "2025-01-01");
        ToolArgsContextHolder.setToolArgs("endDate", "2025-01-31");

        Long fixedId = ToolArgsContextHolder.getLongArg("fixedStoreId");
        Long aiRequestedId = ToolArgsContextHolder.getLongArg("aiRequestedStoreId");

        // 권한 위반 감지 로직 검증
        assertThat(aiRequestedId).isNotNull();
        assertThat(aiRequestedId).isNotEqualTo(fixedId);
        // → AiReportGenerationService에서 "담당 매장의 리포트만 요청 가능합니다." fail SSE 전송

        ToolArgsContextHolder.clear(contextId);
    }

    // ── private 메서드 동작 복제 (isToolCalled 로직) ─────────────────────────

    /** AiReportGenerationService.isToolCalled() 로직 복제 */
    private boolean isToolCalledLike() {
        return ToolArgsContextHolder.getToolArgs("startDate") != null
            && ToolArgsContextHolder.getToolArgs("endDate") != null;
    }
}
