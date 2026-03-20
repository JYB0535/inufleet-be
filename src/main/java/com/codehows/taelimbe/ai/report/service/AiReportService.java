package com.codehows.taelimbe.ai.report.service;

import com.codehows.taelimbe.ai.chat.dto.ChatPromptRequest;
import com.codehows.taelimbe.ai.report.dto.AiReportResponse;
import com.codehows.taelimbe.ai.report.entity.AiReport;
import com.codehows.taelimbe.ai.report.repository.AiReportRepository;
import com.codehows.taelimbe.ai.report.repository.RawReportProjection;
import com.codehows.taelimbe.user.entity.User;
import com.codehows.taelimbe.user.repository.UserRepository;
import com.codehows.taelimbe.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class AiReportService {

    private final AiReportRepository aiReportRepository;
    private final UserRepository userRepository;
    private final AiReportGenerationService aiReportGenerationService;

    // CRUD: 보고서 목록 조회
    public List<AiReportResponse> findAllReports(UserPrincipal user) {
        return aiReportRepository.findAllByUserIdOrderByCreatedAtDesc(user.userId())
                .stream()
                .map(AiReportResponse::from)
                .toList();
    }

    // CRUD: Raw 보고서 조회
    public RawReportProjection findRawReport(Long reportId, UserPrincipal user) {
        AiReport report = aiReportRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("보고서를 찾을 수 없습니다."));

        if (!user.isAdmin() && !report.getUser().getId().equals(user.userId())) {
            throw new SecurityException("보고서 접근 권한이 없습니다.");
        }

        return aiReportRepository.findRawReportById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("보고서를 찾을 수 없습니다."));
    }

    // CRUD: 보고서 삭제
    public void deleteReport(Long reportId, UserPrincipal user) {
        AiReport report = aiReportRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("보고서를 찾을 수 없습니다."));

        if (!report.getUser().getId().equals(user.userId())) {
            throw new SecurityException("삭제 권한이 없습니다.");
        }

        aiReportRepository.delete(report);
    }

    // 보고서 생성 트리거 — 빈 경계를 넘어 @Async 호출하여 프록시 정상 작동
    public void initiateReportGeneration(
            String conversationId,
            ChatPromptRequest req,
            UserPrincipal principal
    ) {
        log.info("보고서 생성 시작 - conversationId: {}", conversationId);

        User user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new IllegalArgumentException("User not found: userId=" + principal.userId()));

        String modifiedMessage = req.getMessage();

        Long storeId = null;
        String storeName = null;

        if (!principal.isAdmin()) {
            storeId = user.getStore().getStoreId();
            storeName = user.getStore().getShopName();
            modifiedMessage += "\n\n[매장명: " + storeName + "]";
        }

        aiReportGenerationService.generateAsync(
                conversationId,
                req.getMessage(),
                modifiedMessage,
                principal,
                storeId,
                storeName
        );
    }
}
