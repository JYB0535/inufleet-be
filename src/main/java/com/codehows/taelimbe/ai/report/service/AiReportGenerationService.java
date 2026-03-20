package com.codehows.taelimbe.ai.report.service;

import com.codehows.taelimbe.ai.common.context.ToolArgsContextHolder;
import com.codehows.taelimbe.ai.report.dto.AiReportResponse;
import com.codehows.taelimbe.ai.report.dto.ReportStatistics;
import com.codehows.taelimbe.ai.report.entity.AiReport;
import com.codehows.taelimbe.ai.report.repository.AiReportRepository;
import com.codehows.taelimbe.ai.report.builder.ReportMarkdownBuilder;
import com.codehows.taelimbe.ai.report.tools.ReportTools;
import com.codehows.taelimbe.common.service.SseService;
import com.codehows.taelimbe.pudureport.service.ReportStatisticsService;
import com.codehows.taelimbe.user.repository.UserRepository;
import com.codehows.taelimbe.auth.security.UserPrincipal;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class AiReportGenerationService {

    // 총 시도 횟수 (1회 초기 + 3회 재시도)
    private static final int MAX_ATTEMPTS = 4;
    private static final String SEPARATOR = "---SEPARATOR---";

    // ── Bean 의존성 (final → @RequiredArgsConstructor 대상) ──────────────────
    private final SseService sseService;
    private final ReportTools reportTools;
    private final AiReportRepository aiReportRepository;
    private final UserRepository userRepository;
    private final ReportStatisticsService reportStatisticsService;
    private final ReportMarkdownBuilder reportMarkdownBuilder;
    private final ChatModel chatModel;

    // ── @Value 필드 주입 (non-final) ─────────────────────────────────────────
    @Value("classpath:prompts/report-system.txt")
    private Resource reportSystemPromptResource;

    @Value("classpath:prompts/report-insight.txt")
    private Resource reportInsightPromptResource;

    // ── @PostConstruct 에서 초기화 (non-final) ────────────────────────────────
    private String reportSystemMessage;
    private String reportInsightTemplate;

    @PostConstruct
    private void init() throws IOException {
        this.reportSystemMessage  = reportSystemPromptResource.getContentAsString(StandardCharsets.UTF_8);
        this.reportInsightTemplate = reportInsightPromptResource.getContentAsString(StandardCharsets.UTF_8);
    }

    @Async("aiReportExecutor")
    public void generateAsync(
            String conversationId,
            String originalMessage,
            String aiMessage,
            UserPrincipal user,
            Long storeId,
            String storeName
    ) {
        try {
            ToolArgsContextHolder.bind(conversationId);

            ToolArgsContextHolder.setToolArgs("isAdmin", String.valueOf(user.isAdmin()));

            if (!user.isAdmin()) {
                ToolArgsContextHolder.setToolArgs("fixedStoreId", String.valueOf(storeId));
                ToolArgsContextHolder.setToolArgs("storeName", storeName);
            }

            if (aiMessage == null || aiMessage.isBlank()) {
                sseService.sendOnceAndComplete(
                        conversationId,
                        "fail",
                        Map.of("message", "보고서 요청 내용이 비어 있습니다.")
                );
                return;
            }

            String generatedDate = LocalDateTime.now()
                    .format(DateTimeFormatter.ofPattern("yyyy년 MM월 dd일"));
            String currentDate = LocalDate.now().toString();

            // ChatClient 1회 생성 후 전 단계에서 재사용
            ChatClient client = ChatClient.builder(chatModel).build();

            // Phase 1: Tool 호출 (날짜 파싱 + 데이터 조회) - iterative retry
            boolean toolCalled = false;
            for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
                String userPrompt = """
                        사용자 요청: %s
                        현재 날짜: %s
                        작성일: %s
                        작업 지시:
                        1. 사용자 요청에서 기간을 해석하세요
                        2. 해석한 날짜로 Tool을 호출하세요
                        3. Tool 호출 후 "완료"라고만 응답하세요
                        """.formatted(aiMessage, currentDate, generatedDate);

                client.prompt()
                        .system(reportSystemMessage + "\n\n오늘 날짜: " + currentDate)
                        .user(userPrompt)
                        .tools(reportTools)
                        .call()
                        .content();

                ToolArgsContextHolder.bind(conversationId);

                if (isToolCalled()) {
                    toolCalled = true;
                    break;
                }

                if (attempt < MAX_ATTEMPTS - 1) {
                    log.warn("Tool not called. Retrying... ({}/{})", attempt + 1, MAX_ATTEMPTS - 1);
                }
            }

            if (!toolCalled) {
                sseService.sendOnceAndComplete(
                        conversationId,
                        "fail",
                        Map.of("message", "데이터 조회 도구가 호출되지 않았습니다.")
                );
                return;
            }

            // 비관리자가 담당 매장 외 다른 매장 보고서를 요청한 경우 차단
            if (!user.isAdmin()) {
                Long fixedId = ToolArgsContextHolder.getLongArg("fixedStoreId");
                Long aiRequestedId = ToolArgsContextHolder.getLongArg("aiRequestedStoreId");
                if (aiRequestedId != null && !aiRequestedId.equals(fixedId)) {
                    sseService.sendOnceAndComplete(
                            conversationId,
                            "fail",
                            Map.of("message", "담당 매장의 리포트만 요청 가능합니다.")
                    );
                    return;
                }
            }

            // Phase 2-3: DB 집계 쿼리로 통계 계산
            String startDate = ToolArgsContextHolder.getToolArgs("startDate");
            String endDate = ToolArgsContextHolder.getToolArgs("endDate");
            String scope = ToolArgsContextHolder.getToolArgs("scope");
            Long resolvedStoreId = "STORE".equals(scope)
                    ? ToolArgsContextHolder.getLongArg("resolvedStoreId")
                    : null;

            LocalDateTime startDt = LocalDate.parse(startDate).atStartOfDay();
            LocalDateTime endDt = LocalDate.parse(endDate).plusDays(1).atStartOfDay();

            ReportStatistics stats = reportStatisticsService.computeStatistics(startDt, endDt, resolvedStoreId);

            if (stats.getTotalJobCount() == 0) {
                sseService.sendOnceAndComplete(
                        conversationId,
                        "fail",
                        Map.of("message",
                                String.format("%s ~ %s 기간에 작업 데이터가 없습니다.", startDate, endDate))
                );
                return;
            }

            // Phase 4: 마크다운 조립 (플레이스홀더 포함)
            String scopeSuffix = resolveScopeSuffix();
            String template = reportMarkdownBuilder.build(
                    stats, generatedDate, startDate, endDate, scopeSuffix);

            // Phase 5: LLM 인사이트 생성
            generateInsight(client, conversationId, stats, template,
                    originalMessage, user, startDate, endDate);

        } catch (Exception e) {
            log.error("AI Report Exception", e);

            sseService.sendOnceAndComplete(
                    conversationId,
                    "fail",
                    Map.of(
                            "message", "보고서 생성 중 오류 발생",
                            "detail", e.getMessage() != null ? e.getMessage() : "알 수 없는 오류"
                    )
            );
        } finally {
            ToolArgsContextHolder.clear(conversationId);
        }
    }

    /**
     * Phase 5: LLM에 통계 요약을 전달하여 인사이트 + 분석/권장사항만 생성
     * 동기적으로 처리 (collectList().block()) - 이미 @Async 스레드에서 실행
     */
    private void generateInsight(ChatClient client, String conversationId, ReportStatistics stats,
                                  String template, String originalMessage,
                                  UserPrincipal user, String startDate, String endDate) {

        String summaryText = stats.toSummaryText();
        String prompt = reportInsightTemplate.replace("{SEP}", SEPARATOR) + summaryText;

        String insightText;
        try {
            Flux<String> insightFlux = client.prompt()
                    .user(prompt)
                    .stream()
                    .content();

            // 동기적 수집 (타임아웃 5분) - 이미 @Async 스레드에서 실행 중
            List<String> chunks = insightFlux
                    .collectList()
                    .block(Duration.ofMinutes(5));

            insightText = chunks != null ? String.join("", chunks) : "";

        } catch (Exception e) {
            log.error("Insight generation error", e);
            insightText = null;
        }

        // Phase 6: 플레이스홀더 교체
        String insight;
        String analysis;

        if (insightText != null && !insightText.isBlank()) {
            if (insightText.contains(SEPARATOR)) {
                String[] parts = insightText.split(SEPARATOR, 2);
                insight = parts[0].trim();
                analysis = parts.length > 1 ? parts[1].trim() : "";
            } else {
                insight = insightText.trim();
                analysis = "";
            }
        } else {
            insight = "인사이트 생성에 실패했습니다.";
            analysis = "분석 생성에 실패했습니다.";
        }

        String finalReport = template
                .replace(ReportMarkdownBuilder.INSIGHT_PLACEHOLDER, insight)
                .replace(ReportMarkdownBuilder.ANALYSIS_PLACEHOLDER, analysis);

        // 저장 + SSE 전송
        AiReport saved = saveReport(
                user, conversationId, originalMessage,
                finalReport, startDate, endDate);

        sseService.sendOnceAndComplete(
                conversationId,
                "savedReport",
                AiReportResponse.from(saved)
        );
    }

    private boolean isToolCalled() {
        return ToolArgsContextHolder.getToolArgs("startDate") != null
                && ToolArgsContextHolder.getToolArgs("endDate") != null;
    }

    private String resolveScopeSuffix() {
        String scope = ToolArgsContextHolder.getToolArgs("scope");
        String storeName = ToolArgsContextHolder.getToolArgs("storeName");

        if ("ALL".equals(scope)) {
            return "(전매장)";
        } else if ("STORE".equals(scope) && storeName != null) {
            return "(" + storeName + ")";
        }
        return "";
    }

    private AiReport saveReport(UserPrincipal user, String conversationId, String prompt, String result,
                                String startDate, String endDate) {
        // findById로 실제 User 엔티티 로드 — @Async 스레드에서 세션 종료 후 AiReportResponse.from()이
        // user.getName()을 호출할 때 프록시(getReferenceById)는 LazyInitializationException 발생
        return aiReportRepository.save(
                AiReport.builder()
                        .conversationId(conversationId)
                        .rawMessage(prompt)
                        .rawReport(result)
                        .startTime(startDate != null ? LocalDate.parse(startDate).atStartOfDay() : null)
                        .endTime(endDate != null ? LocalDate.parse(endDate).atTime(23, 59, 59) : null)
                        .user(userRepository.findById(user.userId()).orElseThrow())
                        .build()
        );
    }
}
