package com.codehows.taelimbe.pudureport.service;

import com.codehows.taelimbe.pudureport.dto.PuduReportListResponse;
import com.codehows.taelimbe.pudureport.dto.PuduReportResponse;
import com.codehows.taelimbe.pudureport.dto.ReportSearchRequest;
import com.codehows.taelimbe.pudureport.entity.PuduReport;
import com.codehows.taelimbe.pudureport.repository.PuduReportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class PuduReportService {

    private final PuduReportRepository puduReportRepository;

    @Transactional(readOnly = true)
    public Page<PuduReportListResponse> findReportsPage(
            ReportSearchRequest req,
            LocalDateTime start,
            LocalDateTime end
    ) {
        Sort sort = Sort.by(
                "desc".equalsIgnoreCase(req.getSortOrder())
                        ? Sort.Direction.DESC
                        : Sort.Direction.ASC,
                req.getSortKey().getValue()
        );

        Pageable pageable = PageRequest.of(req.getPage(), req.getSize(), sort);

        Page<PuduReport> result;

        // 검색 조건 storeId 우선, 없으면 권한 storeId
        Long effectiveStoreId = req.getStoreId();

        if (req.getSn() != null && !req.getSn().isBlank()) {
            result = puduReportRepository
                    .findBySnAndStartTimeBetween(req.getSn(), start, end, pageable);
        } else if (effectiveStoreId != null) {
            result = puduReportRepository
                    .findPageByStoreIdAndStartTimeBetween(effectiveStoreId, start, end, pageable);
        } else {
            result = puduReportRepository
                    .findPageByStartTimeBetween(start, end, pageable);
        }

        return result.map(PuduReportListResponse::from);
    }

    // 특이사항 저장
    @Transactional
    public PuduReportResponse updateRemark(Long puduReportId, String remark) {

        PuduReport report = puduReportRepository.findById(puduReportId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Report not found: " + puduReportId)
                );

        // 특이사항 업데이트
        report.updateRemark(remark);

        // save는 선택이지만 명시적으로 해주는 게 좋음
        puduReportRepository.save(report);

        return PuduReportResponse.from(report);
    }

    // 대시보드용 보고서 조회 — storeId null이면 전체 매장, 아니면 특정 매장
    @Transactional(readOnly = true)
    public List<PuduReportListResponse> findReportsForDashboard(Long storeId, String start, String end) {
        return storeId == null ? findAllStoreReports(start, end) : findReportsByStore(storeId, start, end);
    }

    private List<PuduReportListResponse> findAllStoreReports(
            String startDate,
            String endDate
    ) {
        LocalDateTime start = LocalDate.parse(startDate).atStartOfDay();
        LocalDateTime end   = LocalDate.parse(endDate).plusDays(1).atStartOfDay();

        return puduReportRepository
                .findByStartTimeBetween(start, end)
                .stream()
                .map(PuduReportListResponse::from)
                .toList();
    }

    private List<PuduReportListResponse> findReportsByStore(
            Long storeId,
            String startDate,
            String endDate
    ) {
        LocalDateTime start = LocalDate.parse(startDate).atStartOfDay();
        LocalDateTime end   = LocalDate.parse(endDate).plusDays(1).atStartOfDay();

        Sort sort = Sort.by(Sort.Direction.DESC, "startTime");

        return puduReportRepository
                .findByDenormStoreIdAndStartTimeBetween(storeId, start, end, sort)
                .stream()
                .map(PuduReportListResponse::from)
                .toList();
    }
}
