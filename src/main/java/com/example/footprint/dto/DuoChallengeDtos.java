package com.example.footprint.dto;

import java.time.LocalDateTime;
import java.util.List;

public class DuoChallengeDtos {

    private DuoChallengeDtos() {
    }

    // 듀오 초대 보내기 요청
    public record InviteRequest(Long inviteeId) {
    }

    // 챌린지 상세 화면에서 보여줄 듀오 상태
    public record Status(
            String state, // NONE, PENDING_SENT, PENDING_RECEIVED, ACCEPTED
            Long inviteId,
            Long partnerId,
            String partnerNickname,
            String partnerProfileImageUrl,
            boolean partnerCompleted
    ) {
    }

    // 내가 받은 듀오 초대 목록
    public record InviteList(
            int totalCount,
            List<InviteItem> invites
    ) {
    }

    public record InviteItem(
            Long inviteId,
            Long questId,
            String questTitle,
            String badgeImageUrl,
            Long inviterId,
            String inviterNickname,
            String inviterProfileImageUrl,
            LocalDateTime createdAt
    ) {
    }

    // 둘 다 완료해서 보여줄 "듀오 챌린지 성공" 축하 팝업 (챌린지 목록 화면 진입 시 한 번만)
    public record Celebration(
            boolean hasCelebration,
            Long inviteId,
            Long questId,
            String questTitle,
            String badgeImageUrl,
            String partnerNickname
    ) {
    }
}
