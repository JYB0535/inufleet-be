package com.codehows.taelimbe.store.entity;

import com.codehows.taelimbe.store.constant.DeleteStatus;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "store")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Getter
@Builder
public class Store {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "store_id")
    private Long storeId;

    @Column(name = "shop_id", nullable = false)
    private Long shopId;

    @Column(name = "shop_name", length = 20, nullable = false)
    private String shopName;

    @Enumerated(EnumType.STRING)
    @Column(name = "delete_status", nullable = false, length = 7)
    @Builder.Default
    private DeleteStatus deleteStatus = DeleteStatus.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "industry_id")
    private Industry industry;

    public void updateShopName(String shopName) {
        this.shopName = shopName;
    }

    public void updateShopId(Long shopId) {
        this.shopId = shopId;
    }

    public void changeIndustry(Industry industry) {
        this.industry = industry;
    }

    public void markDeleted() {
        this.deleteStatus = DeleteStatus.DELETED;
    }
}
