package com.codehows.taelimbe.ai.embedding.scheduler;

import com.codehows.taelimbe.ai.embedding.repository.EmbedFileRepository;
import com.codehows.taelimbe.ai.embedding.repository.EmbedRepository;
import com.codehows.taelimbe.ai.embedding.service.EmbeddingStoreManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.annotation.Scheduled;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.*;

/**
 * VectorStoreOrphanCleanupScheduler 단위 테스트
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("VectorStoreOrphanCleanupScheduler 단위 테스트")
class VectorStoreOrphanCleanupSchedulerTest {

    @Mock
    private EmbeddingStoreManager embeddingStoreManager;
    @Mock
    private EmbedRepository embedRepository;
    @Mock
    private EmbedFileRepository embedFileRepository;

    @InjectMocks
    private VectorStoreOrphanCleanupScheduler scheduler;

    // ── Cron 표현식 검증 ─────────────────────────────────────────────────────

    @Test
    @DisplayName("스케줄 cron 표현식 확인 - 매일 02:00 (Asia/Seoul)")
    void testCronExpression() throws Exception {
        Method method = VectorStoreOrphanCleanupScheduler.class.getDeclaredMethod("cleanupOrphanVectors");
        Scheduled scheduled = method.getAnnotation(Scheduled.class);

        assertThat(scheduled).isNotNull();
        assertThat(scheduled.cron())
            .as("cron 표현식: 매일 02:00 (Asia/Seoul)")
            .isEqualTo("0 0 2 * * *");
        assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
    }

    // ── 정리 로직 검증 ────────────────────────────────────────────────────────

    @Test
    @DisplayName("고아 벡터 없을 때: deleteDocuments 미호출")
    void testNoOrphanVectors() {
        when(embedRepository.findAllEmbedKeys()).thenReturn(Set.of("key-1", "key-2"));
        when(embedFileRepository.findAllEmbedKeys()).thenReturn(Set.of("key-3"));
        when(embeddingStoreManager.findAllStoredEmbedKeys())
            .thenReturn(Set.of("key-1", "key-2", "key-3")); // 모두 유효

        scheduler.cleanupOrphanVectors();

        verify(embeddingStoreManager, never()).deleteDocuments(any());
    }

    @Test
    @DisplayName("고아 벡터 있을 때: 고아 키만 삭제")
    void testOrphanVectorsDeleted() {
        when(embedRepository.findAllEmbedKeys()).thenReturn(Set.of("key-1"));
        when(embedFileRepository.findAllEmbedKeys()).thenReturn(Set.of("key-2"));
        when(embeddingStoreManager.findAllStoredEmbedKeys())
            .thenReturn(new java.util.HashSet<>(Set.of("key-1", "key-2", "orphan-key-A", "orphan-key-B")));

        scheduler.cleanupOrphanVectors();

        // 고아 키 2건 삭제
        verify(embeddingStoreManager).deleteDocuments("orphan-key-A");
        verify(embeddingStoreManager).deleteDocuments("orphan-key-B");
        // 유효 키는 삭제 안됨
        verify(embeddingStoreManager, never()).deleteDocuments("key-1");
        verify(embeddingStoreManager, never()).deleteDocuments("key-2");
    }

    @Test
    @DisplayName("pgvector에 저장된 키가 없을 때: 아무 동작 없음")
    void testEmptyStoredKeys() {
        when(embedRepository.findAllEmbedKeys()).thenReturn(Set.of("key-1"));
        when(embedFileRepository.findAllEmbedKeys()).thenReturn(Set.of());
        when(embeddingStoreManager.findAllStoredEmbedKeys()).thenReturn(Set.of());

        scheduler.cleanupOrphanVectors();

        verify(embeddingStoreManager, never()).deleteDocuments(any());
    }

    @Test
    @DisplayName("DB 키 없고 pgvector에만 있을 때: 전체 삭제")
    void testAllStoredKeysAreOrphans() {
        when(embedRepository.findAllEmbedKeys()).thenReturn(Set.of());
        when(embedFileRepository.findAllEmbedKeys()).thenReturn(Set.of());
        when(embeddingStoreManager.findAllStoredEmbedKeys())
            .thenReturn(new java.util.HashSet<>(Set.of("orphan-1", "orphan-2", "orphan-3")));

        scheduler.cleanupOrphanVectors();

        verify(embeddingStoreManager, times(3)).deleteDocuments(any());
    }

    @Test
    @DisplayName("EmbeddingStoreManager 예외 발생 시: 예외 전파 없이 로그만 기록")
    void testExceptionHandled() {
        when(embedRepository.findAllEmbedKeys()).thenThrow(new RuntimeException("DB 연결 실패"));

        assertThatCode(() -> scheduler.cleanupOrphanVectors())
            .doesNotThrowAnyException();
    }
}
