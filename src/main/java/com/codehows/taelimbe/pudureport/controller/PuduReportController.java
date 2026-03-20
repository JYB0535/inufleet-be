package com.codehows.taelimbe.pudureport.controller;

import com.codehows.taelimbe.pudureport.dto.*;
import com.codehows.taelimbe.pudureport.service.PuduReportService;
import com.codehows.taelimbe.pudureport.sync.PuduReportSyncService;
import com.codehows.taelimbe.pudureport.sync.PuduSyncStatusHolder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/reports")
public class PuduReportController {

    private final PuduReportSyncService puduReportSyncService;
    private final PuduReportService puduReportService;
    private final PuduSyncStatusHolder statusHolder;

    @PostMapping(value = "/sync/all-stores/historical",
                 produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter syncAllStoresFullHistorical() {
        List<Long> storeIds = puduReportSyncService.getAllStoreIds();
        String clientId = UUID.randomUUID().toString();
        PuduSyncStatusHolder.StartResult result =
                statusHolder.createEmitterAndTryStart(clientId, storeIds.size());

        // 락 획득 성공한 경우에만 비동기 실행 시작
        if (result.started()) {
            puduReportSyncService.runFullHistoricalSync(storeIds);
        }

        return result.emitter();
    }

    // 새로고침 복원용 — 현재 동기화 상태 조회
    @GetMapping("/sync/status")
    public ResponseEntity<Map<String, Object>> syncStatus() {
        return ResponseEntity.ok(statusHolder.currentStatus());
    }


    // 특이사항 입력
    @PutMapping("/{puduReportId}/remark")
    public ResponseEntity<PuduReportResponse> updateRemark(
            @PathVariable Long puduReportId,
            @Valid @RequestBody RemarkUpdateRequest req
    ) {
        PuduReportResponse dto = puduReportService.updateRemark(
                puduReportId,
                req.getRemark()
        );
        return ResponseEntity.ok(dto);
    }

    @PostMapping("/search")
    public ResponseEntity<Page<PuduReportListResponse>> getReports(
            @Valid @RequestBody ReportSearchRequest req
    ) {
        LocalDateTime s = req.getStartDate().atStartOfDay();
        LocalDateTime e = req.getEndDate().atTime(LocalTime.MAX);

        return ResponseEntity.ok(puduReportService.findReportsPage(req, s, e));
    }

    // 해당 store의 report 조회
    @GetMapping
    public ResponseEntity<List<PuduReportListResponse>> getReportsForDashboard(
            @RequestParam(value = "storeId", required = false) Long storeId,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate
    ) {
        // 기본값: 최근 7일
        String resolvedStart = startDate != null ? startDate : LocalDate.now().minusDays(7).toString();
        String resolvedEnd   = endDate   != null ? endDate   : LocalDate.now().toString();

        return ResponseEntity.ok(
                puduReportService.findReportsForDashboard(storeId, resolvedStart, resolvedEnd)
        );
    }

}
