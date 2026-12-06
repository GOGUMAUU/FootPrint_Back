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
            List<BadgeFriend> friends,
            // 듀오 챌린지로 친구와 함께 달성한 배지인지 여부
            boolean isDuo,
            // 함께한 듀오 파트너 (듀오가 아니면 null)
            BadgeFriend duoPartner
    ) {
    }

    public record BadgeFriend(
            Long userId,
            String nickname,
            String profileImageUrl
    ) {
    }
}
