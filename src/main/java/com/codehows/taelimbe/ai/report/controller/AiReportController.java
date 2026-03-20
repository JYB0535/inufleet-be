package com.codehows.taelimbe.ai.report.controller;

import com.codehows.taelimbe.ai.chat.dto.ChatPromptRequest;
import com.codehows.taelimbe.ai.report.dto.AiReportResponse;
import com.codehows.taelimbe.ai.report.repository.RawReportProjection;
import com.codehows.taelimbe.ai.report.service.AiReportService;
import com.codehows.taelimbe.common.service.SseService;
import com.codehows.taelimbe.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/ai/reports")
public class AiReportController {

    private final AiReportService aiReportService;
    private final SseService sseService;

    // 보고서 목록 조회
    @GetMapping
    public ResponseEntity<List<AiReportResponse>> getAllReports(
            Authentication authentication
    ) {
        UserPrincipal user = (UserPrincipal) authentication.getPrincipal();
        return ResponseEntity.ok(aiReportService.findAllReports(user));
    }

    // 보고서 생성 시작 — SSE 스트림 직접 반환
    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter createReport(
            @RequestParam String conversationId,
            @Valid @RequestBody ChatPromptRequest req,
            Authentication authentication
    ) {
        UserPrincipal user = (UserPrincipal) authentication.getPrincipal();
        // emitter 먼저 등록 후 @Async 서비스 호출 (순서 필수)
        SseEmitter emitter = sseService.createEmitter(conversationId);
        aiReportService.initiateReportGeneration(conversationId, req, user);
        return emitter;
    }

    // Raw 보고서 조회
    @GetMapping("/{reportId}/raw")
    public ResponseEntity<RawReportProjection> getRawReport(
            @PathVariable Long reportId,
            Authentication authentication
    ) {
        UserPrincipal user = (UserPrincipal) authentication.getPrincipal();
        return ResponseEntity.ok(aiReportService.findRawReport(reportId, user));
    }

    @DeleteMapping("/{reportId}")
    public ResponseEntity<Void> deleteReport(
            @PathVariable Long reportId,
            Authentication authentication
    ) {
        UserPrincipal user = (UserPrincipal) authentication.getPrincipal();
        aiReportService.deleteReport(reportId, user);
        return ResponseEntity.ok().build();
    }
}
