package com.example.footprint.dto;

import java.time.LocalDateTime;
import java.util.List;

public record BadgeListResponse(
        int totalCount,
        List<BadgeItem> badges
) {
    public record BadgeItem(
            Long questId,
            String badgeName,
            String badgeImageUrl,
            LocalDateTime earnedAt,
            // 같은 챌린지를 달성한 내 팔로잉 친구
            List<BadgeFriend> friends
    ) {
    }

    public record BadgeFriend(
            Long userId,
            String nickname,
            String profileImageUrl
    ) {
    }
}
