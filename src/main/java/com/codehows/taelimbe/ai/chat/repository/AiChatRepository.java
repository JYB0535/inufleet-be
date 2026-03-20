package com.codehows.taelimbe.ai.chat.repository;

import com.codehows.taelimbe.ai.chat.entity.AiChat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiChatRepository extends JpaRepository<AiChat, Long> {

    // [쿼리메서드] 특정 대화의 모든 메시지 조회 — 메시지 순서(messageIndex) 오름차순
    List<AiChat> findByConversationIdOrderByMessageIndex(String conversationId);

    // [JPQL] 특정 대화의 마지막 메시지 인덱스 조회 — 없으면 -1 반환
    @Query("SELECT COALESCE(MAX(c.messageIndex), -1) FROM AiChat c WHERE c.conversationId = :conversationId")
    Long findMaxMessageIndexByConversationId(@Param("conversationId") String conversationId);

    // [JPQL/JOIN] 사용자별 대화 목록 조회 — 각 대화의 첫 번째 USER 메시지만 User JOIN FETCH (N+1 방지)
    @Query("""
        SELECT c FROM AiChat c JOIN FETCH c.user
        WHERE c.user.id = :userId
          AND c.senderType = com.codehows.taelimbe.ai.chat.constant.SenderType.USER
          AND c.messageIndex = (
              SELECT MIN(c2.messageIndex) FROM AiChat c2
              WHERE c2.conversationId = c.conversationId
                AND c2.senderType = com.codehows.taelimbe.ai.chat.constant.SenderType.USER
          )
        ORDER BY c.createdAt DESC
    """)
    List<AiChat> findFirstUserMessagePerConversation(@Param("userId") Long userId);
}
