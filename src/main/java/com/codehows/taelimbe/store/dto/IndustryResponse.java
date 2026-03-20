package com.codehows.taelimbe.store.dto;

import com.codehows.taelimbe.store.entity.Industry;
import lombok.*;

@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class IndustryResponse {

    private Long industryId;
    private String industryName;

    public static IndustryResponse from(Industry industry) {
        if (industry == null) return null;
        return IndustryResponse.builder()
                .industryId(industry.getIndustryId())
                .industryName(industry.getIndustryName())
                .build();
    }
}
