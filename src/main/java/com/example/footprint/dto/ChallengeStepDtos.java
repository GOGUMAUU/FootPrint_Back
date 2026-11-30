package com.example.footprint.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.example.footprint.entity.QuestType;

// 챌린지 상세 및 방명록 기반 차수 인증 DTO
public class ChallengeStepDtos {

    private ChallengeStepDtos() {
    }

    // 챌린지 상세
    public record Detail(
            Long challengeId,
            String title,
            String description,
            String region,
            QuestType questType,
            String category,          // DEFAULT, MINE, FOLLOWING, OTHER
            Long creatorId,
            String creatorNickname,
            String badgeIconUrl,      // badge:heritage 또는 이미지 URL
            int totalSteps,
            int completedSteps,
            int progressPercent,
            boolean isCompleted,
            LocalDateTime completedAt,
            long completedCount,
            List<Step> steps
    ) {
    }

    // 차수 정보
    public record Step(
            Long stepId,
            int stepOrder,
            String title,
            String placeName,
            String address,
            BigDecimal latitude,
            BigDecimal longitude,
            int radiusMeters,
            boolean completed,
            LocalDateTime completedAt,
            Long guestbookId
    ) {
    }

    // 인증에 사용할 수 있는 내 방명록
    public record GuestbookCandidate(
            Long guestbookId,
            String content,
            String locationName,
            String visibility,
            LocalDateTime createdAt,
            double distanceMeters
    ) {
    }

    public record GuestbookCandidates(
            Long stepId,
            int radiusMeters,
            List<GuestbookCandidate> guestbooks
    ) {
    }

    // 방명록 인증 요청
    public record VerifyRequest(
            Long guestbookId
    ) {
    }

    // 방명록 인증 결과
    public record VerifyResponse(
            Long stepId,
            int completedSteps,
            int totalSteps,
            int progressPercent,
            boolean challengeCompleted,
            String badgeIconUrl
    ) {
    }
}
