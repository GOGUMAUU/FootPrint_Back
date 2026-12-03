package com.example.footprint.service;

import com.example.footprint.dto.BadgeListResponse;
import com.example.footprint.entity.User;
import com.example.footprint.entity.UserQuest;
import com.example.footprint.repository.BlockRepository;
import com.example.footprint.repository.FollowRepository;
import com.example.footprint.repository.UserQuestRepository;
import com.example.footprint.security.CurrentUserProvider;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class BadgeService {

    private final UserQuestRepository userQuestRepository;
    private final CurrentUserProvider currentUserProvider;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final UserService userService;

    public BadgeService(
            UserQuestRepository userQuestRepository,
            CurrentUserProvider currentUserProvider,
            FollowRepository followRepository,
            BlockRepository blockRepository,
            UserService userService
    ) {
        this.userQuestRepository = userQuestRepository;
        this.currentUserProvider = currentUserProvider;
        this.followRepository = followRepository;
        this.blockRepository = blockRepository;
        this.userService = userService;
    }

    // 현재 사용자가 획득한 배지 목록 조회
    @Transactional(readOnly = true)
    public BadgeListResponse getMyBadges() {

        // 현재 로그인한 사용자 ID
        Long userId = currentUserProvider.id();

        // 완료한 챌린지만 최근 완료 순으로 조회
        List<UserQuest> completedQuests = userQuestRepository
                .findByUser_UserIdAndIsCompletedTrueOrderByCompletedAtDesc(
                        userId
                );

        // 같은 챌린지를 달성한 친구 (챌린지 ID → 친구 목록)
        Map<Long, List<BadgeListResponse.BadgeFriend>> friendsByQuest =
                findFriendsByQuest(userId, completedQuests);

        // 완료한 챌린지를 배지 정보로 변환
        List<BadgeListResponse.BadgeItem> badges = completedQuests.stream()
                .map(userQuest -> new BadgeListResponse.BadgeItem(
                        userQuest.getQuest().getQuestId(),
                        userQuest.getQuest().getTitle(),
                        userQuest.getQuest().getBadgeImageUrl(),
                        userQuest.getCompletedAt(),
                        friendsByQuest.getOrDefault(
                                userQuest.getQuest().getQuestId(),
                                Collections.emptyList()
                        )
                ))
                .toList();

        return new BadgeListResponse(
                badges.size(),
                badges
        );
    }

    // 특정 사용자(친구)가 획득한 배지 목록 조회 (프로필 화면용)
    @Transactional(readOnly = true)
    public BadgeListResponse getUserBadges(Long targetUserId) {

        Long viewerId = currentUserProvider.id();

        // 비공개 계정·차단 관계와 동일한 규칙으로 접근 권한 확인
        userService.requireContentAccess(viewerId, targetUserId);

        List<UserQuest> completedQuests = userQuestRepository
                .findByUser_UserIdAndIsCompletedTrueOrderByCompletedAtDesc(
                        targetUserId
                );

        // 나(조회자) 기준으로, 같은 배지를 달성한 내 친구 표시
        Map<Long, List<BadgeListResponse.BadgeFriend>> friendsByQuest =
                findFriendsByQuest(viewerId, completedQuests);

        List<BadgeListResponse.BadgeItem> badges = completedQuests.stream()
                .map(userQuest -> new BadgeListResponse.BadgeItem(
                        userQuest.getQuest().getQuestId(),
                        userQuest.getQuest().getTitle(),
                        userQuest.getQuest().getBadgeImageUrl(),
                        userQuest.getCompletedAt(),
                        friendsByQuest.getOrDefault(
                                userQuest.getQuest().getQuestId(),
                                Collections.emptyList()
                        )
                ))
                .toList();

        return new BadgeListResponse(
                badges.size(),
                badges
        );
    }

    // 내가 팔로우(승인)한 친구 중 같은 챌린지를 달성한 사람 찾기
    private Map<Long, List<BadgeListResponse.BadgeFriend>> findFriendsByQuest(
            Long userId,
            List<UserQuest> completedQuests
    ) {
        Map<Long, List<BadgeListResponse.BadgeFriend>> result = new HashMap<>();

        if (completedQuests.isEmpty()) {
            return result;
        }

        Set<Long> friendIds = new HashSet<>(
                followRepository.findAcceptedFollowingIds(userId)
        );

        if (friendIds.isEmpty()) {
            return result;
        }

        Set<Long> questIds = new HashSet<>();

        for (UserQuest userQuest : completedQuests) {
            questIds.add(userQuest.getQuest().getQuestId());
        }

        // 차단 여부는 친구마다 한 번만 확인
        Map<Long, Boolean> blocked = new HashMap<>();

        for (UserQuest friendQuest : userQuestRepository
                .findByQuest_QuestIdInAndUser_UserIdInAndIsCompletedTrueOrderByCompletedAtAsc(
                        questIds,
                        friendIds
                )) {

            User friend = friendQuest.getUser();

            // 탈퇴한 친구 제외
            if (friend.getDeletedAt() != null) {
                continue;
            }

            // 차단 관계 제외
            boolean isBlocked = blocked.computeIfAbsent(
                    friend.getUserId(),
                    id -> blockRepository.between(userId, id)
            );

            if (isBlocked) {
                continue;
            }

            result.computeIfAbsent(
                    friendQuest.getQuest().getQuestId(),
                    id -> new ArrayList<>()
            ).add(new BadgeListResponse.BadgeFriend(
                    friend.getUserId(),
                    friend.getNickname(),
                    friend.getProfileImageUrl()
            ));
        }

        return result;
    }
}
