package com.example.footprint.service;

import com.example.footprint.dto.BadgeListResponse;
import com.example.footprint.entity.QuestDuoInvite;
import com.example.footprint.entity.User;
import com.example.footprint.entity.UserQuest;
import com.example.footprint.repository.BlockRepository;
import com.example.footprint.repository.FollowRepository;
import com.example.footprint.repository.QuestDuoInviteRepository;
import com.example.footprint.repository.UserQuestRepository;
import com.example.footprint.repository.UserQuestStepRepository;
import com.example.footprint.security.CurrentUserProvider;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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
    private final QuestDuoInviteRepository questDuoInviteRepository;
    private final UserQuestStepRepository userQuestStepRepository;

    public BadgeService(
            UserQuestRepository userQuestRepository,
            CurrentUserProvider currentUserProvider,
            FollowRepository followRepository,
            BlockRepository blockRepository,
            UserService userService,
            QuestDuoInviteRepository questDuoInviteRepository,
            UserQuestStepRepository userQuestStepRepository
    ) {
        this.userQuestRepository = userQuestRepository;
        this.currentUserProvider = currentUserProvider;
        this.followRepository = followRepository;
        this.blockRepository = blockRepository;
        this.userService = userService;
        this.questDuoInviteRepository = questDuoInviteRepository;
        this.userQuestStepRepository = userQuestStepRepository;
    }

    // 현재 사용자가 획득한 배지 목록 조회
    @Transactional(readOnly = true)
    public BadgeListResponse getMyBadges() {
        Long userId = currentUserProvider.id();
        return buildBadgeList(userId, userId);
    }

    // 특정 사용자(친구)가 획득한 배지 목록 조회 (프로필 화면용)
    @Transactional(readOnly = true)
    public BadgeListResponse getUserBadges(Long targetUserId) {

        Long viewerId = currentUserProvider.id();

        // 비공개 계정·차단 관계와 동일한 규칙으로 접근 권한 확인
        userService.requireContentAccess(viewerId, targetUserId);

        return buildBadgeList(viewerId, targetUserId);
    }

    // 내가 획득한 배지 삭제 (해당 챌린지의 완료 기록과 인증 기록을 모두 초기화함:
    // 처음부터 다시 인증하면 배지를 새로 받을 수 있음. 듀오 배지라면 파트너 쪽
    // 배지도 "둘 다 완료"가 아니게 되어 함께 사라짐)
    @Transactional
    public void deleteMyBadge(Long questId) {

        Long userId = currentUserProvider.id();

        UserQuest userQuest = userQuestRepository
                .findByUser_UserIdAndQuest_QuestId(userId, questId)
                .filter(uq -> Boolean.TRUE.equals(uq.getIsCompleted()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "삭제할 배지를 찾을 수 없습니다."
                ));

        userQuestStepRepository.deleteByUserIdAndQuestId(userId, questId);
        userQuestRepository.delete(userQuest);
    }

    // 배지 목록 조회 공통 로직 (본인/타인 공용)
    private BadgeListResponse buildBadgeList(Long viewerId, Long targetUserId) {

        List<UserQuest> completedQuests = userQuestRepository
                .findByUser_UserIdAndIsCompletedTrueOrderByCompletedAtDesc(
                        targetUserId
                );

        // 같은 챌린지를 달성한 친구 (챌린지 ID → 친구 목록)
        Map<Long, List<BadgeListResponse.BadgeFriend>> friendsByQuest =
                findFriendsByQuest(viewerId, completedQuests);

        Set<Long> questIds = new HashSet<>();
        for (UserQuest userQuest : completedQuests) {
            questIds.add(userQuest.getQuest().getQuestId());
        }

        // 듀오 챌린지로 수락된 페어링 (챌린지 ID → 파트너 정보)
        Map<Long, DuoPairing> duoByQuest =
                findDuoPairings(targetUserId, questIds);

        List<BadgeListResponse.BadgeItem> badges = new ArrayList<>();

        for (UserQuest userQuest : completedQuests) {

            Long questId = userQuest.getQuest().getQuestId();
            DuoPairing duo = duoByQuest.get(questId);

            // 듀오 챌린지인데 파트너가 아직 완료 못 했으면 배지 미지급
            if (duo != null && duo.partnerCompletedAt() == null) {
                continue;
            }

            boolean isDuo = duo != null;

            // 듀오는 둘 다 끝낸 시점(더 늦게 끝낸 쪽)을 획득 시각으로 표시
            LocalDateTime earnedAt = isDuo
                    ? later(userQuest.getCompletedAt(), duo.partnerCompletedAt())
                    : userQuest.getCompletedAt();

            badges.add(new BadgeListResponse.BadgeItem(
                    questId,
                    userQuest.getQuest().getTitle(),
                    userQuest.getQuest().getBadgeImageUrl(),
                    earnedAt,
                    friendsByQuest.getOrDefault(
                            questId, Collections.emptyList()
                    ),
                    isDuo,
                    isDuo ? duo.partner() : null
            ));
        }

        // 듀오로 함께 딴 배지를 최상단에 노출, 그 외는 기존 완료 순서 유지
        badges.sort(
                Comparator.comparing(
                        (BadgeListResponse.BadgeItem item) -> !item.isDuo()
                ).thenComparing(
                        BadgeListResponse.BadgeItem::earnedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                )
        );

        return new BadgeListResponse(badges.size(), badges);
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

    // 완료한 챌린지들 중 듀오로 수락된 페어링과, 파트너의 완료 시각을 조회
    private Map<Long, DuoPairing> findDuoPairings(
            Long userId,
            Set<Long> questIds
    ) {
        Map<Long, DuoPairing> result = new HashMap<>();

        if (questIds.isEmpty()) {
            return result;
        }

        List<QuestDuoInvite> invites = questDuoInviteRepository
                .findAcceptedByQuestIdsAndUser(questIds, userId);

        if (invites.isEmpty()) {
            return result;
        }

        // 파트너별 (챌린지, 완료 시각) 조회를 한 번에 처리
        Set<Long> partnerIds = new HashSet<>();
        Map<Long, User> partnerByQuest = new HashMap<>();

        for (QuestDuoInvite invite : invites) {

            Long questId = invite.getQuest().getQuestId();

            User partner = userId.equals(invite.getInviter().getUserId())
                    ? invite.getInvitee()
                    : invite.getInviter();

            partnerIds.add(partner.getUserId());
            partnerByQuest.put(questId, partner);
        }

        Map<String, LocalDateTime> completedAtByQuestAndUser = new HashMap<>();

        for (UserQuest partnerQuest : userQuestRepository
                .findByQuest_QuestIdInAndUser_UserIdInAndIsCompletedTrueOrderByCompletedAtAsc(
                        questIds,
                        partnerIds
                )) {

            String key = partnerQuest.getQuest().getQuestId()
                    + ":" + partnerQuest.getUser().getUserId();

            completedAtByQuestAndUser.put(key, partnerQuest.getCompletedAt());
        }

        for (Map.Entry<Long, User> entry : partnerByQuest.entrySet()) {

            Long questId = entry.getKey();
            User partner = entry.getValue();

            String key = questId + ":" + partner.getUserId();

            LocalDateTime partnerCompletedAt =
                    completedAtByQuestAndUser.get(key);

            result.put(questId, new DuoPairing(
                    new BadgeListResponse.BadgeFriend(
                            partner.getUserId(),
                            partner.getNickname(),
                            partner.getProfileImageUrl()
                    ),
                    partnerCompletedAt
            ));
        }

        return result;
    }

    private static LocalDateTime later(
            LocalDateTime a,
            LocalDateTime b
    ) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.isAfter(b) ? a : b;
    }

    // 듀오 챌린지 페어링 정보 (파트너, 파트너의 완료 시각)
    private record DuoPairing(
            BadgeListResponse.BadgeFriend partner,
            LocalDateTime partnerCompletedAt
    ) {
    }
}
