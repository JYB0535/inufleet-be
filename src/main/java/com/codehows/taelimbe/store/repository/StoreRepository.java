package com.codehows.taelimbe.store.repository;

import com.codehows.taelimbe.store.constant.DeleteStatus;
import com.codehows.taelimbe.store.entity.Store;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StoreRepository extends JpaRepository<Store, Long> {

    // [쿼리메서드] 삭제 상태별 매장 전체 조회
    List<Store> findAllByDeleteStatus(DeleteStatus deleteStatus);

    // [JPQL/페이징] 활성 매장 페이징 조회 — Industry LEFT JOIN FETCH (N+1 방지), COUNT 쿼리 분리 최적화
    @Query(value = "SELECT s FROM Store s LEFT JOIN FETCH s.industry WHERE s.deleteStatus = :status",
           countQuery = "SELECT COUNT(s) FROM Store s WHERE s.deleteStatus = :status")
    Page<Store> findAllWithIndustry(@Param("status") DeleteStatus status, Pageable pageable);
}
