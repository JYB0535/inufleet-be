package com.codehows.taelimbe.robot.entity;

import com.codehows.taelimbe.robot.constant.ProductCode;
import com.codehows.taelimbe.store.entity.Store;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "robot")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Robot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "robot_id")
    private Long robotId;

    @Column(nullable = false, unique = true)
    private String sn;

    @Column(nullable = false, unique = true)
    private String mac;

    private String nickname;
    private Boolean online;
    private Integer battery;
    private Integer status;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_code")
    private ProductCode productCode;

    @Column(name = "is_charging")
    private Boolean isCharging;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id", nullable = false)
    private Store store;

    // ================= Update Methods =================
    public void updateRobotInfo(String nickname, Boolean online, Integer battery,
                                Integer status, ProductCode productCode, Boolean isCharging) {
        this.nickname = nickname;
        this.online = online;
        this.battery = battery;
        this.status = status;
        this.productCode = productCode;
        this.isCharging = isCharging;
    }

    public void changeStore(Store store) {
        this.store = store;
    }
}
