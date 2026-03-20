package com.codehows.taelimbe.sync.service;

import com.codehows.taelimbe.store.entity.Store;
import com.codehows.taelimbe.store.repository.StoreRepository;
import com.codehows.taelimbe.sync.dto.SyncRecordDTO;
import com.codehows.taelimbe.sync.entity.SyncRecord;
import com.codehows.taelimbe.sync.repository.SyncRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@Slf4j
@RequiredArgsConstructor
public class SyncRecordService {

    private final SyncRecordRepository syncRecordRepository;
    private final StoreRepository storeRepository;

    /** SyncRecord 조회 or 생성 (즉시 저장) */
    private SyncRecord getOrCreate(Long storeId) {
        return syncRecordRepository.findByStore_StoreId(storeId)
                .orElseGet(() -> {
                    Store store = storeRepository.getReferenceById(storeId);
                    return syncRecordRepository.save(SyncRecord.create(store));
                });
    }

    /** 일반 매장 sync timestamp */
    @Transactional
    public void updateStoreSyncTime(Long storeId, LocalDateTime syncTime) {
        SyncRecord record = getOrCreate(storeId);
        record.updateLastSyncTime(syncTime);
    }

    /** 벌크 UPDATE: 전체 SyncRecord의 lastSyncTime/globalSyncTime을 한 번에 갱신 */
    @Transactional
    public void bulkUpdateAllSyncTimes(LocalDateTime syncTime) {
        syncRecordRepository.bulkUpdateAllSyncTimes(syncTime);
    }

    /** 프론트 조회용 DTO — storeId 직접 수신 */
    @Transactional(readOnly = true)
    public SyncRecordDTO findLastSyncTime(Long storeId) {
        if (storeId == null) {
            return new SyncRecordDTO();
        }

        return syncRecordRepository.findByStore_StoreId(storeId)
                .map(r -> SyncRecordDTO.builder()
                        .lastSyncTime(r.getLastSyncTime())
                        .globalSyncTime(r.getGlobalSyncTime())
                        .build())
                .orElseGet(SyncRecordDTO::new);
    }
}
