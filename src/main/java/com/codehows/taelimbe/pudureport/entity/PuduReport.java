package com.codehows.taelimbe.pudureport.entity;

import com.codehows.taelimbe.common.entity.BaseEntity;
import com.codehows.taelimbe.robot.entity.Robot;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "pudu_report",
        uniqueConstraints = {
                @UniqueConstraint(name = "unique_reportId", columnNames = {"report_id"})
        },
        indexes = {
                @Index(name = "idx_pudu_start_time", columnList = "start_time"),
                @Index(name = "idx_pudu_storeid_starttime", columnList = "store_id, start_time"),
                @Index(name = "idx_pudu_sn_starttime", columnList = "sn, start_time")
        })
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PuduReport extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "pudu_report_id")
    private Long puduReportId;

    @Column(name = "report_id")
    private Long reportId;

    @Column(name = "status")
    private Integer status;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "clean_time")
    private Float cleanTime;

    @Column(name = "task_area")
    private Float taskArea;

    @Column(name = "clean_area")
    private Float cleanArea;

    @Column(name = "mode")
    private Integer mode;

    @Column(name = "cost_battery")
    private Long costBattery;

    @Column(name = "cost_water")
    private Long costWater;

    @Column(name = "map_name", length = 255)
    private String mapName;

    @Column(name = "map_url", length = 255)
    private String mapUrl;

    @Column(name = "remark", columnDefinition = "TEXT")
    private String remark;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "robot_id")
    private Robot robot;

    // 반정규화: Robot → Store 조인 제거용
    @Column(name = "store_id")
    private Long storeId;

    // 반정규화: Robot 조인 제거용
    @Column(name = "sn", length = 50)
    private String sn;

    public void updateRemark(String remark) {
        this.remark = remark;
    }

}