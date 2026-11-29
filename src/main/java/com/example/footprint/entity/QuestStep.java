package com.example.footprint.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "quest_steps",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_quest_step_order",
                        columnNames = {"quest_id", "step_order"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuestStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "step_id")
    private Long stepId;

    // 소속 챌린지
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quest_id", nullable = false)
    private Quest quest;

    // 차수 번호 (1~5)
    @Column(name = "step_order", nullable = false)
    private Integer stepOrder;

    // 차수별 챌린지 제목
    @Column(name = "title", nullable = false, length = 100)
    private String title;

    // 인증 장소 이름
    @Column(name = "place_name", length = 255)
    private String placeName;

    // 인증 장소 주소
    @Column(name = "address", length = 255)
    private String address;

    // 인증 장소 위도
    @Column(
            name = "target_latitude",
            nullable = false,
            precision = 10,
            scale = 8
    )
    private BigDecimal targetLatitude;

    // 인증 장소 경도
    @Column(
            name = "target_longitude",
            nullable = false,
            precision = 11,
            scale = 8
    )
    private BigDecimal targetLongitude;

    // 인증 반경 (기본 200m)
    @Builder.Default
    @Column(name = "target_radius", nullable = false)
    private Integer targetRadius = 200;
}