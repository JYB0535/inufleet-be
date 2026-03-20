package com.codehows.taelimbe.robot.repository;

import com.codehows.taelimbe.robot.constant.ProductCode;
import com.codehows.taelimbe.robot.entity.Robot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RobotRepository extends JpaRepository<Robot, Long> {

    // [쿼리메서드] SN(일련번호)으로 로봇 단건 조회
    Optional<Robot> findBySn(String sn);

    // [쿼리메서드] SN 목록으로 로봇 배치 조회
    List<Robot> findBySnIn(Collection<String> sns);

    // [JPQL/JOIN] 매장 ID + 제품코드 다중 조건 조회 — Store JOIN FETCH (N+1 방지)
    @Query("""
        select r from Robot r
        join fetch r.store
        where r.store.storeId = :storeId
          and r.productCode in :codes
    """)
    List<Robot> findAllByStoreIdAndProductCodeIn(
            @Param("storeId") Long storeId,
            @Param("codes") List<ProductCode> codes);

    // [JPQL/JOIN] 제품코드 다중 조건 전체 조회 — Store JOIN FETCH (N+1 방지)
    @Query("""
        select r from Robot r
        join fetch r.store
        where r.productCode in :codes
    """)
    List<Robot> findAllByProductCodeIn(@Param("codes") List<ProductCode> codes);
}
