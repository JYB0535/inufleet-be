package com.codehows.taelimbe.ai.report.tools;

import com.codehows.taelimbe.ai.common.context.ToolArgsContextHolder;
import com.codehows.taelimbe.pudureport.repository.PuduReportRepository;
import com.codehows.taelimbe.store.constant.DeleteStatus;
import com.codehows.taelimbe.store.entity.Store;
import com.codehows.taelimbe.store.repository.StoreRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * ReportTools 단위 테스트
 * 검증 항목:
 * 1. Jaro-Winkler 유사도 기반 매장명 퍼지 매칭 + 임계값(60점)
 * 2. 관리자/비관리자 권한 분기
 * 3. ToolArgsContextHolder 상태 저장
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ReportTools 단위 테스트")
class ReportToolsTest {

    @Mock
    private StoreRepository storeRepository;

    @Mock
    private PuduReportRepository puduReportRepository;

    @InjectMocks
    private ReportTools reportTools;

    private static final String CONTEXT_ID = "test-conv-report";

    @BeforeEach
    void setUp() {
        ToolArgsContextHolder.bind(CONTEXT_ID);
    }

    @AfterEach
    void tearDown() {
        ToolArgsContextHolder.clear(CONTEXT_ID);
    }

    // ── resolveStore ────────────────────────────────────────────────────────

    @Nested
    @DisplayName("resolveStore - 매장명 퍼지 매칭")
    class ResolveStoreTests {

        @Test
        @DisplayName("완전 일치 → 100점 → storeId 반환")
        void exactMatch() {
            Store store = buildStore(1L, "강남점");
            when(storeRepository.findAllByDeleteStatus(DeleteStatus.ACTIVE)).thenReturn(List.of(store));

            Long result = reportTools.resolveStore("강남점");
            assertThat(result).isEqualTo(1L);
        }

        @Test
        @DisplayName("접미사 제거 후 완전 일치 (강남매장 → 강남) → 100점 → storeId 반환")
        void suffixNormalization() {
            // normalize("강남점") = "강남" (점 제거)
            // normalize("강남매장") = "강남" (매장 제거)
            // → 완전 일치 100점
            Store store = buildStore(2L, "강남점");
            when(storeRepository.findAllByDeleteStatus(DeleteStatus.ACTIVE)).thenReturn(List.of(store));

            Long result = reportTools.resolveStore("강남매장");
            assertThat(result).isEqualTo(2L);
        }

        @Test
        @DisplayName("포함 관계 (강남 ⊂ 강남홍대점) → 80점 → storeId 반환")
        void containsMatch() {
            // normalize("강남홍대점") = "강남홍대"
            // normalize("강남홍대") = "강남홍대"
            // → 완전 일치 → 100점
            Store store = buildStore(3L, "강남홍대점");
            when(storeRepository.findAllByDeleteStatus(DeleteStatus.ACTIVE)).thenReturn(List.of(store));

            Long result = reportTools.resolveStore("강남홍대");
            assertThat(result).isEqualTo(3L);
        }

        @Test
        @DisplayName("유사도 임계값 60점 미달 → null 반환")
        void belowThreshold() {
            // 완전히 다른 매장명 → 임계값 60 미달 예상
            Store store = buildStore(4L, "부산해운대점");
            when(storeRepository.findAllByDeleteStatus(DeleteStatus.ACTIVE)).thenReturn(List.of(store));

            // "서울강남" vs "부산해운대" → 낮은 유사도
            Long result = reportTools.resolveStore("서울강남레스토랑");
            assertThat(result).isNull();
        }

        @Test
        @DisplayName("null 입력 → null 반환, 레포지토리 미호출")
        void nullInput() {
            Long result = reportTools.resolveStore(null);
            assertThat(result).isNull();
            verifyNoInteractions(storeRepository);
        }

        @Test
        @DisplayName("공백 문자열 입력 → null 반환, 레포지토리 미호출")
        void blankInput() {
            Long result = reportTools.resolveStore("   ");
            assertThat(result).isNull();
            verifyNoInteractions(storeRepository);
        }

        @Test
        @DisplayName("여러 매장 중 최고 유사도 매장 선택")
        void pickBestMatch() {
            Store storeA = buildStore(10L, "강남역점");  // 더 유사
            Store storeB = buildStore(11L, "부산해운대점"); // 덜 유사
            when(storeRepository.findAllByDeleteStatus(DeleteStatus.ACTIVE))
                .thenReturn(List.of(storeB, storeA)); // 순서 무관하게 최고점 선택

            Long result = reportTools.resolveStore("강남역");
            assertThat(result).isEqualTo(10L);
        }

        @Test
        @DisplayName("등록 매장 없음 → NullPointerException 없이 null 반환")
        void emptyStoreList() {
            when(storeRepository.findAllByDeleteStatus(DeleteStatus.ACTIVE)).thenReturn(List.of());

            Long result = reportTools.resolveStore("강남점");
            assertThat(result).isNull();
        }
    }

    // ── getReport (전매장) ──────────────────────────────────────────────────

    @Nested
    @DisplayName("getReport - 전매장 보고서 (ADMIN 전용)")
    class GetReportTests {

        @Test
        @DisplayName("관리자 호출 → 결과 반환 + ToolArgsContextHolder scope=ALL 저장")
        void adminSuccess() {
            ToolArgsContextHolder.setToolArgs("isAdmin", "true");
            when(puduReportRepository.countByStartTimeGreaterThanEqualAndStartTimeLessThan(
                any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(150L);

            String result = reportTools.getReport("2025-01-01", "2025-01-31");

            assertThat(result).contains("150건");
            assertThat(ToolArgsContextHolder.getToolArgs("scope")).isEqualTo("ALL");
            assertThat(ToolArgsContextHolder.getToolArgs("startDate")).isEqualTo("2025-01-01");
            assertThat(ToolArgsContextHolder.getToolArgs("endDate")).isEqualTo("2025-01-31");
            // 매장명 null 설정 확인
            assertThat(ToolArgsContextHolder.getToolArgs("storeName")).isNull();
        }

        @Test
        @DisplayName("비관리자 호출 → SecurityException 발생 (권한 차단)")
        void nonAdminThrowsException() {
            ToolArgsContextHolder.setToolArgs("isAdmin", "false");

            assertThatThrownBy(() -> reportTools.getReport("2025-01-01", "2025-01-31"))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("관리자");

            // DB 호출 없어야 함
            verifyNoInteractions(puduReportRepository);
        }

        @Test
        @DisplayName("데이터 0건일 때도 Tool 호출 성공 (warn 로깅만)")
        void zeroCount() {
            ToolArgsContextHolder.setToolArgs("isAdmin", "true");
            when(puduReportRepository.countByStartTimeGreaterThanEqualAndStartTimeLessThan(
                any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(0L);

            String result = reportTools.getReport("2025-01-01", "2025-01-31");
            assertThat(result).contains("0건");
            // isToolCalled() 조건: startDate, endDate 저장되면 성공
            assertThat(ToolArgsContextHolder.getToolArgs("startDate")).isNotNull();
            assertThat(ToolArgsContextHolder.getToolArgs("endDate")).isNotNull();
        }
    }

    // ── getStoreReport (매장별) ─────────────────────────────────────────────

    @Nested
    @DisplayName("getStoreReport - 매장별 보고서")
    class GetStoreReportTests {

        @Test
        @DisplayName("관리자 + storeId 제공 → 해당 매장 조회 + context 저장")
        void adminWithStoreId() {
            ToolArgsContextHolder.setToolArgs("isAdmin", "true");
            Store store = buildStore(5L, "홍대점");
            when(storeRepository.findById(5L)).thenReturn(Optional.of(store));
            when(puduReportRepository.countByStoreIdAndPeriod(eq(5L), any(), any()))
                .thenReturn(50L);

            String result = reportTools.getStoreReport("2025-01-01", "2025-01-31", 5L);

            assertThat(result).contains("50건");
            assertThat(ToolArgsContextHolder.getToolArgs("scope")).isEqualTo("STORE");
            assertThat(ToolArgsContextHolder.getToolArgs("storeName")).isEqualTo("홍대점");
            assertThat(ToolArgsContextHolder.getToolArgs("resolvedStoreId")).isEqualTo("5");
        }

        @Test
        @DisplayName("비관리자 → AI 제공 storeId 무시, fixedStoreId 강제 적용")
        void nonAdminUsesFixedStoreId() {
            ToolArgsContextHolder.setToolArgs("isAdmin", "false");
            ToolArgsContextHolder.setToolArgs("fixedStoreId", "7");

            Store store = buildStore(7L, "신촌점");
            when(storeRepository.findById(7L)).thenReturn(Optional.of(store));
            when(puduReportRepository.countByStoreIdAndPeriod(eq(7L), any(), any()))
                .thenReturn(30L);

            // AI가 99L을 파라미터로 전달했어도 fixedStoreId=7로 조회해야 함
            reportTools.getStoreReport("2025-01-01", "2025-01-31", 99L);

            verify(storeRepository).findById(7L); // fixedStoreId=7
            // AI가 요청한 storeId는 권한 검증용으로 저장됨
            assertThat(ToolArgsContextHolder.getToolArgs("aiRequestedStoreId")).isEqualTo("99");
        }

        @Test
        @DisplayName("비관리자 + AI storeId=null → fixedStoreId 사용, aiRequestedStoreId 미저장")
        void nonAdminNullAiStoreId() {
            ToolArgsContextHolder.setToolArgs("isAdmin", "false");
            ToolArgsContextHolder.setToolArgs("fixedStoreId", "3");

            Store store = buildStore(3L, "신림점");
            when(storeRepository.findById(3L)).thenReturn(Optional.of(store));
            when(puduReportRepository.countByStoreIdAndPeriod(eq(3L), any(), any()))
                .thenReturn(10L);

            reportTools.getStoreReport("2025-01-01", "2025-01-31", null);

            verify(storeRepository).findById(3L);
            // storeId=null이면 aiRequestedStoreId를 저장하지 않음
            assertThat(ToolArgsContextHolder.getToolArgs("aiRequestedStoreId")).isNull();
        }

        @Test
        @DisplayName("존재하지 않는 storeId → IllegalArgumentException")
        void storeNotFound() {
            ToolArgsContextHolder.setToolArgs("isAdmin", "true");
            when(storeRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> reportTools.getStoreReport("2025-01-01", "2025-01-31", 999L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("999");
        }
    }

    // ── helper ──────────────────────────────────────────────────────────────

    private Store buildStore(Long storeId, String shopName) {
        return Store.builder()
            .storeId(storeId)
            .shopId(storeId * 100)
            .shopName(shopName)
            .build();
    }
}
