package com.example.footprint.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.footprint.entity.UserQuestStep;

public interface UserQuestStepRepository
        extends JpaRepository<UserQuestStep, Long> {

    // 특정 사용자의 특정 챌린지 인증 기록
    List<UserQuestStep> findByUserIdAndQuestId(Long userId, Long questId);

    // 같은 차수 인증 여부
    boolean existsByUserIdAndStepId(Long userId, Long stepId);

    // 특정 사용자의 특정 챌린지 완료 차수 수
    long countByUserIdAndQuestId(Long userId, Long questId);
}
