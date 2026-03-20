package com.codehows.taelimbe.ai.report.tools;

import com.codehows.taelimbe.ai.common.context.ToolArgsContextHolder;
import com.codehows.taelimbe.pudureport.repository.PuduReportRepository;
import com.codehows.taelimbe.store.constant.DeleteStatus;
import com.codehows.taelimbe.store.entity.Store;
import com.codehows.taelimbe.store.repository.StoreRepository;
import org.apache.commons.text.similarity.JaroWinklerSimilarity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ReportTools {

    private static final JaroWinklerSimilarity JARO_WINKLER = new JaroWinklerSimilarity();

    private final StoreRepository storeRepository;
    private final PuduReportRepository puduReportRepository;

    public static final String DATE_RULES = """
        날짜 규칙:
        - "어제" → 어제 날짜.
        - "오늘" → 오늘 날짜.
        - "지난주"/"저번주" → 지난주 월~일.
        - "이번주" → 이번주 월~일.
        - "이번달" → 이번 달 1일~말일.
        - 연도가 없는 경우: "n월" → 올해 n월 데이터 조회
        - 연도 + 월이 있는 경우: "YYYY년 n월" → 해당 연도 n월 데이터 조회
        - "최근 7일" → 오늘 기준 7일 전 ~ 오늘.
        - 기간이 두 개 이상의 연도에 걸쳐도 하나의 연속된 날짜 범위로 변환.
        날짜는 반드시 YYYY-MM-DD 형식으로 전달해야 합니다.""";

    @Tool(description = "(ADMIN 전용) "
        + "관리자가 요청한 기간에 해당하는 전매장 청소 로봇 운영 데이터를 조회합니다."
        + DATE_RULES)
    public String getReport(
            @ToolParam(description = "조회 시작일 (YYYY-MM-DD)") String startDate,
            @ToolParam(description = "조회 종료일 (YYYY-MM-DD)") String endDate
    ) {
        boolean isAdmin = ToolArgsContextHolder.getBooleanArg("isAdmin");

        if (!isAdmin) {
            throw new SecurityException("전매장 보고서는 관리자만 조회 가능합니다.");
        }

        ToolArgsContextHolder.setToolArgs("startDate", startDate);
        ToolArgsContextHolder.setToolArgs("endDate", endDate);
        ToolArgsContextHolder.setToolArgs("scope", "ALL");
        ToolArgsContextHolder.setToolArgs("storeName", null);

        log.info("[AI TOOL CALL] getReport({}, {})", startDate, endDate);

        LocalDateTime startDt = LocalDate.parse(startDate).atStartOfDay();
        LocalDateTime endDt = LocalDate.parse(endDate).plusDays(1).atStartOfDay();
        long count = puduReportRepository.countByStartTimeGreaterThanEqualAndStartTimeLessThan(startDt, endDt);

        if (count == 0) {
            log.warn("[AI TOOL CALL] 결과 없음: {} ~ {}", startDate, endDate);
        }

        return "조회 완료: " + count + "건";
    }

    @Tool(description = "매장 단위 청소 로봇 보고서 데이터를 조회합니다.\n\n"
        + "- USER: fixedStoreId만 허용.\n"
        + "- ADMIN: resolveStore 결과 storeId 사용."
        + DATE_RULES)
    public String getStoreReport(
            @ToolParam(description = "조회 시작일 (YYYY-MM-DD)") String startDate,
            @ToolParam(description = "조회 종료일 (YYYY-MM-DD)") String endDate,
            @ToolParam(description = "매장 ID (null이면 전매장)") Long storeId
    ) {
        ToolArgsContextHolder.setToolArgs("startDate", startDate);
        ToolArgsContextHolder.setToolArgs("endDate", endDate);

        boolean isAdmin = ToolArgsContextHolder.getBooleanArg("isAdmin");

        Long resolvedStoreId;

        if (isAdmin) {
            resolvedStoreId = storeId;
        } else {
            resolvedStoreId = ToolArgsContextHolder.getLongArg("fixedStoreId");
            // AI가 요청한 storeId가 있으면 기록 (비관리자 권한 검증용)
            if (storeId != null) {
                ToolArgsContextHolder.setToolArgs("aiRequestedStoreId", String.valueOf(storeId));
            }
        }

        Store store = storeRepository.findById(resolvedStoreId)
                .orElseThrow(() -> new IllegalArgumentException("Store not found: storeId=" + resolvedStoreId));

        ToolArgsContextHolder.setToolArgs("scope", "STORE");
        ToolArgsContextHolder.setToolArgs("storeName", store.getShopName());
        ToolArgsContextHolder.setToolArgs("resolvedStoreId", String.valueOf(resolvedStoreId));

        LocalDateTime startDt = LocalDate.parse(startDate).atStartOfDay();
        LocalDateTime endDt = LocalDate.parse(endDate).plusDays(1).atStartOfDay();
        long count = puduReportRepository.countByStoreIdAndPeriod(resolvedStoreId, startDt, endDt);

        return "조회 완료: " + count + "건";
    }

    @Tool(description = """
    사용자 입력에서 추출한 매장명 후보를
    현재 등록된 매장 목록과 비교하여
    가장 유사한 매장의 storeId를 반환합니다.
    판단 불가 시 null 반환.
    """)
    public Long resolveStore(
            @ToolParam(description = "매장명 후보") String shopNameCandidate
    ) {
        if (shopNameCandidate == null || shopNameCandidate.isBlank()) {
            return null;
        }

        List<Store> stores = storeRepository.findAllByDeleteStatus(DeleteStatus.ACTIVE);
        Store best = null;
        int bestScore = 0;

        for (Store store : stores) {
            int score = similarityScore(shopNameCandidate, store.getShopName());
            if (score > bestScore) {
                bestScore = score;
                best = store;
            }
        }

        return bestScore >= 60 ? best.getStoreId() : null;
    }

    private int similarityScore(String input, String target) {
        if (input == null || target == null) return 0;

        String a = normalize(input);
        String b = normalize(target);

        if (a.isEmpty() || b.isEmpty()) return 0;

        // 정규화 후 완전 일치
        if (a.equals(b)) return 100;

        // 한쪽이 다른 쪽을 포함 (접미사 제거 후)
        if (b.contains(a) || a.contains(b)) return 80;

        // Jaro-Winkler 유사도 (0.0 ~ 1.0 → 0 ~ 100)
        return (int) (JARO_WINKLER.apply(a, b) * 100);
    }

    private String normalize(String s) {
        return s.toLowerCase()
                .replaceAll("(점|매장|지점|본점|호점|식당|카페)", "")
                .replaceAll("\\s+", "");
    }
}
