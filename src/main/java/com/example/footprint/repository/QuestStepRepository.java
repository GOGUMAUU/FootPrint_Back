package com.example.footprint.repository;

import com.example.footprint.entity.QuestStep;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuestStepRepository
        extends JpaRepository<QuestStep, Long> {

    // 특정 챌린지의 전체 차수 조회
    // 1차부터 오름차순으로 정렬
    List<QuestStep> findByQuest_QuestIdOrderByStepOrderAsc(
            Long questId
    );

    // 특정 챌린지의 특정 차수 조회
    Optional<QuestStep> findByQuest_QuestIdAndStepOrder(
            Long questId,
            Integer stepOrder
    );

    // 특정 챌린지의 전체 차수 개수 조회
    long countByQuest_QuestId(Long questId);
}