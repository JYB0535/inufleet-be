package com.codehows.taelimbe.sync.repository;

import com.codehows.taelimbe.sync.entity.SyncRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface SyncRecordRepository extends JpaRepository<SyncRecord, Long> {

    // [쿼리메서드] 매장 ID로 동기화 기록 단건 조회
    Optional<SyncRecord> findByStore_StoreId(Long storeId);

    // [Modifying] 전체 동기화 시간 일괄 갱신 — lastSyncTime·globalSyncTime 한 번에 업데이트
    @Modifying(clearAutomatically = true)
    @Query("UPDATE SyncRecord sr SET sr.lastSyncTime = :syncTime, sr.globalSyncTime = :syncTime")
    int bulkUpdateAllSyncTimes(@Param("syncTime") LocalDateTime syncTime);
}
