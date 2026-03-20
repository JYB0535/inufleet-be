package com.codehows.taelimbe.user.repository;

import com.codehows.taelimbe.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // [쿼리메서드] 로그인 ID 중복 존재 확인
    boolean existsByLoginId(String loginId);

    // [쿼리메서드] 로그인 ID로 사용자 단건 조회 (Store 미로딩)
    Optional<User> findByLoginId(String loginId);

    // [JPQL/JOIN] 로그인 ID로 사용자 조회 — Store LEFT JOIN FETCH (store_id NULL 허용, N+1 방지)
    @Query("SELECT u FROM User u LEFT JOIN FETCH u.store WHERE u.loginId = :loginId")
    Optional<User> findByLoginIdWithStore(String loginId);

    // [EntityGraph] 매장 소속 사용자 전체 조회 — Store 즉시로딩
    @EntityGraph(attributePaths = {"store"})
    List<User> findByStore_StoreId(Long storeId);

    // [EntityGraph] 매장 소속 사용자 페이징 조회 — Store 즉시로딩
    @EntityGraph(attributePaths = {"store"})
    Page<User> findByStore_StoreId(Long storeId, Pageable pageable);

    // [Modifying] 사용자 논리 삭제 — deleted=true, deletedAt 타임스탬프 기록
    @Modifying
    @Query("UPDATE User u SET u.deleted = true, u.deletedAt = CURRENT_TIMESTAMP WHERE u.id = :id")
    void softDeleteById(Long id);

    // [Modifying] 사용자 물리 삭제 — DB row 영구 제거
    @Modifying
    @Query("DELETE FROM User u WHERE u.id = :id")
    void hardDeleteById(Long id);
}
