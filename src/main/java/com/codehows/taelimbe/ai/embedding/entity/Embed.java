package com.codehows.taelimbe.ai.embedding.entity;

import com.codehows.taelimbe.ai.embedding.constant.EmbedSourceType;
import com.codehows.taelimbe.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@Table(name = "embed",
        indexes = {
                @Index(name = "idx_embed_qna_id", columnList = "qnaId")
        })
public class Embed extends BaseEntity {

    @Id
    private String embedKey;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String embedValue;

    @Enumerated(EnumType.STRING)
    private EmbedSourceType sourceType; // TEXT

    // QnA 임베딩일 때만 값 있음
    private Long qnaId;

    public static Embed createText(String key, String value, Long qnaId) {
        return Embed.builder()
                .embedKey(key)
                .embedValue(value)
                .sourceType(EmbedSourceType.TEXT)
                .qnaId(qnaId)
                .build();
    }
}
