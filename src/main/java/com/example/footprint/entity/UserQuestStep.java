package com.example.footprint.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 사용자별 챌린지 차수 인증 기록
@Entity
@Table(name = "user_quest_steps")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserQuestStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_quest_step_id")
    private Long userQuestStepId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "quest_id", nullable = false)
    private Long questId;

    @Column(name = "step_id", nullable = false)
    private Long stepId;

    // 인증에 사용한 방명록 (방명록 삭제 시 null)
    @Column(name = "guestbook_id")
    private Long guestbookId;

    @Column(name = "completed_at", nullable = false)
    private LocalDateTime completedAt;
}
