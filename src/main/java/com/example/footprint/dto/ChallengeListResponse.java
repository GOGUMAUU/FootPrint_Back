package com.example.footprint.dto;

import java.util.List;
import java.math.BigDecimal;
import com.example.footprint.entity.QuestType;

public record ChallengeListResponse(
        int LocalChallenges_totalCount,
        List<ChallengeItem> challenges
) {
    public record ChallengeItem(
            Long challengeId,
            String title,
            String region,
            String category,
            String iconUrl,
            boolean isCompleted,
            BigDecimal latitude,
            BigDecimal longitude,
            long completedCount,
            Long creatorId,
            QuestType questType,
            // 전체 차수 / 내가 인증한 차수
            int totalSteps,
            int completedSteps,
            // 듀오 챌린지 여부 및 파트너 완료 여부 (목록에서 진행률을 50%로 보정하기 위함)
            boolean isDuo,
            boolean duoPartnerCompleted
    ) {}
}