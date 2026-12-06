
package com.example.footprint.service;

import com.example.footprint.dto.ChallengeDetailResponse;
import com.example.footprint.dto.ChallengeListResponse;
import com.example.footprint.entity.Quest;
import com.example.footprint.repository.QuestRepository;
import com.example.footprint.dto.VerifyLocationRequest;
import com.example.footprint.dto.VerifyLocationResponse;
import com.example.footprint.util.GeoUtils;
import com.example.footprint.repository.UserQuestRepository;
import com.example.footprint.security.CurrentUserProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.example.footprint.repository.FollowRepository;
import com.example.footprint.entity.QuestType;
import com.example.footprint.repository.BlockRepository;
import com.example.footprint.entity.User;
import java.util.Set;
import java.util.HashSet;
import java.util.Locale;
import java.util.List;
import com.example.footprint.dto.CreateChallengeRequest;
import com.example.footprint.entity.QuestStep;
import com.example.footprint.repository.QuestStepRepository;
import com.example.footprint.repository.UserRepository;
import com.example.footprint.repository.UserQuestStepRepository;
import com.example.footprint.entity.QuestDuoInvite;
import com.example.footprint.entity.UserQuest;
import com.example.footprint.repository.QuestDuoInviteRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ChallengeService {


    private final QuestRepository questRepository;
    private final UserQuestRepository userQuestRepository;
    private final CurrentUserProvider currentUserProvider;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final QuestStepRepository questStepRepository;
    private final UserRepository userRepository;
    private final UserQuestStepRepository userQuestStepRepository;
    private final QuestDuoInviteRepository questDuoInviteRepository;

    private static final int CHALLENGE_RADIUS = 200;

    private static final Set<String> VALID_BADGE_IDS = Set.of(
            "mountain", "ocean", "forest", "flower",
            "sunset", "camping", "camera", "aquarium",
            "animal", "walking", "heritage", "amusement",
            "library", "performance", "museum", "night",
            "snow", "fitness", "cafe", "dessert",
            "food", "shopping", "gift", "trophy",
            "mascot1", "mascot2", "mascot3", "mascot4"
    );

    private static final Set<String> VALID_REGIONS = Set.of(
            "서울", "경기", "인천", "강원",
            "충북", "충남", "대전", "세종",
            "전북", "전남", "광주", "경북",
            "경남", "대구", "울산", "부산", "제주"
    );
    public ChallengeService(
            QuestRepository questRepository,
            UserQuestRepository userQuestRepository,
            CurrentUserProvider currentUserProvider,
            FollowRepository followRepository,
            BlockRepository blockRepository,
            QuestStepRepository questStepRepository,
            UserRepository userRepository,
            UserQuestStepRepository userQuestStepRepository,
            QuestDuoInviteRepository questDuoInviteRepository
    ) {
        this.userQuestStepRepository = userQuestStepRepository;
        this.questRepository = questRepository;
        this.userQuestRepository = userQuestRepository;
        this.currentUserProvider = currentUserProvider;
        this.followRepository = followRepository;
        this.blockRepository = blockRepository;
        this.questStepRepository = questStepRepository;
        this.userRepository = userRepository;
        this.questDuoInviteRepository = questDuoInviteRepository;
    }

    @Transactional
    public Long createChallenge(CreateChallengeRequest request) {

        Long userId = currentUserProvider.id();

        User creator = userRepository
                .findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "사용자를 찾을 수 없습니다."
                ));

        // 입력값 검증
        validateCreateChallengeRequest(request);

        List<CreateChallengeRequest.ChallengeStepRequest> steps =
                request.steps();

        // 차수 개수에 따라 챌린지 유형 결정
        QuestType questType = steps.size() == 1
                ? QuestType.SINGLE
                : QuestType.MULTI;

        // 첫 번째 인증 장소를 대표 위치로 사용
        CreateChallengeRequest.ChallengeStepRequest firstStep =
                steps.get(0);

        // 챌린지 전체 정보 저장
        Quest quest = Quest.builder()
                .title(request.title().trim())
                .description(request.description() == null
                        ? null
                        : request.description().trim())
                .regionName(request.region())
                .targetLatitude(normalizeCoordinate(firstStep.latitude()))
                .targetLongitude(normalizeCoordinate(firstStep.longitude()))
                .targetRadius(CHALLENGE_RADIUS)
                .badgeImageUrl("badge:" + request.badgeId())
                .creator(creator)
                .questType(questType)
                .build();

        Quest savedQuest = questRepository.save(quest);

        // 차수별 정보 생성
        List<QuestStep> questSteps = new ArrayList<>();

        for (int i = 0; i < steps.size(); i++) {

            CreateChallengeRequest.ChallengeStepRequest step =
                    steps.get(i);

            String stepTitle = questType == QuestType.SINGLE
                    ? request.title().trim()
                    : step.title().trim();

            QuestStep questStep = QuestStep.builder()
                    .quest(savedQuest)
                    .stepOrder(i + 1)
                    .title(stepTitle)
                    .placeName(step.placeName().trim())
                    .address(step.address().trim())
                    .targetLatitude(normalizeCoordinate(step.latitude()))
                    .targetLongitude(normalizeCoordinate(step.longitude()))
                    .targetRadius(CHALLENGE_RADIUS)
                    .build();

            questSteps.add(questStep);
        }

        // 전체 차수 저장
        questStepRepository.saveAll(questSteps);

        return savedQuest.getQuestId();
    }

    private void validateCreateChallengeRequest(
            CreateChallengeRequest request
    ) {
        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "챌린지 정보가 필요합니다."
            );
        }

        // 배지 검증
        if (request.badgeId() == null
                || !VALID_BADGE_IDS.contains(request.badgeId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "올바른 배지를 선택해 주세요."
            );
        }

        // 지역 검증
        if (request.region() == null
                || !VALID_REGIONS.contains(request.region())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "올바른 지역을 선택해 주세요."
            );
        }

        // 전체 제목 검증
        validateRequiredText(
                request.title(), 100, "챌린지 제목"
        );

        // 설명 검증
        if (request.description() != null
                && request.description().length() > 65535) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "챌린지 설명이 너무 깁니다."
            );
        }

        // 차수 개수 검증
        if (request.steps() == null
                || request.steps().isEmpty()
                || request.steps().size() > 5) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "챌린지는 1차부터 최대 5차까지 생성할 수 있습니다."
            );
        }

        boolean isMulti = request.steps().size() > 1;

        // 차수별 정보 검증
        for (int i = 0; i < request.steps().size(); i++) {

            CreateChallengeRequest.ChallengeStepRequest step =
                    request.steps().get(i);

            String prefix = (i + 1) + "차 ";

            if (step == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        prefix + "챌린지 정보가 필요합니다."
                );
            }

            if (isMulti) {
                validateRequiredText(
                        step.title(), 100, prefix + "챌린지 제목"
                );
            }

            validateRequiredText(
                    step.placeName(), 255, prefix + "인증 장소 이름"
            );

            validateRequiredText(
                    step.address(), 255, prefix + "인증 장소 주소"
            );

            if (step.latitude() == null
                    || step.latitude().compareTo(BigDecimal.valueOf(-90)) < 0
                    || step.latitude().compareTo(BigDecimal.valueOf(90)) > 0
                    || step.longitude() == null
                    || step.longitude().compareTo(BigDecimal.valueOf(-180)) < 0
                    || step.longitude().compareTo(BigDecimal.valueOf(180)) > 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        prefix + "인증 장소 좌표가 올바르지 않습니다."
                );
            }
        }
    }

    private void validateRequiredText(
            String value,
            int maxLength,
            String fieldName
    ) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + "을(를) 입력해 주세요."
            );
        }

        if (value.trim().length() > maxLength) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + "은(는) "
                            + maxLength + "자 이하로 입력해 주세요."
            );
        }
    }

    private BigDecimal normalizeCoordinate(BigDecimal coordinate) {
        return coordinate.setScale(8, RoundingMode.HALF_UP);
    }
    @Transactional(readOnly = true)
    public ChallengeListResponse getAllChallenges() {
        return getAllChallenges(null, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public ChallengeListResponse getAllChallenges(
            String category,
            String region,
            QuestType questType,
            Boolean isCompleted,
            String keyword
    ) {
        Long userId = currentUserProvider.id();

        // 현재 사용자가 팔로우하는 사용자 ID 목록
        Set<Long> followingIds = new HashSet<>(
                followRepository.findAcceptedFollowingIds(userId)
        );

        List<Quest> quests = questRepository.findAll();

        List<Quest> visibleQuests =
                quests.stream()

                        // 삭제된 챌린지 제외
                        .filter(quest -> quest.getDeletedAt() == null)

                        // 지역 필터
                        .filter(quest ->
                                region == null
                                        || region.isBlank()
                                        || region.equals(quest.getRegionName())
                        )

                        // 챌린지 유형 필터
                        .filter(quest ->
                                questType == null
                                        || questType == quest.getQuestType()
                        )

                        // 제목 검색
                        .filter(quest ->
                                keyword == null
                                        || keyword.isBlank()
                                        || quest.getTitle()
                                        .toLowerCase(Locale.ROOT)
                                        .contains(keyword.trim()
                                                .toLowerCase(Locale.ROOT))
                        )

                        // 챌린지 조회 권한 확인
                        .filter(quest -> {
                            User creator = quest.getCreator();

                            // 기본 챌린지
                            if (creator == null) {
                                return true;
                            }

                            Long creatorId = creator.getUserId();

                            // 탈퇴한 사용자의 챌린지 제외
                            if (creator.getDeletedAt() != null) {
                                return false;
                            }

                            // 내가 만든 챌린지
                            if (userId.equals(creatorId)) {
                                return true;
                            }

                            // 서로 차단 관계인 경우 제외
                            if (blockRepository.between(userId, creatorId)) {
                                return false;
                            }

                            // 비공개 계정은 승인된 팔로워만 조회 가능
                            if (creator.isPrivateAccount()) {
                                return followingIds.contains(creatorId);
                            }

                            // 공개 계정은 조회 가능
                            return true;
                        })

                        .toList();

        // 목록에 나올 챌린지들 중, 내가 듀오로 진행 중인 것과 그 파트너의 완료 여부를 한 번에 조회
        // (목록 화면에서도 진행률을 50%로 보정해서 보여주기 위함)
        Set<Long> visibleQuestIds = visibleQuests.stream()
                .map(Quest::getQuestId)
                .collect(Collectors.toSet());

        Map<Long, Long> duoPartnerIdByQuestId = new HashMap<>();

        for (QuestDuoInvite invite
                : questDuoInviteRepository.findAcceptedByQuestIdsAndUser(
                        visibleQuestIds, userId)) {

            Long partnerId = invite.getInviter().getUserId().equals(userId)
                    ? invite.getInvitee().getUserId()
                    : invite.getInviter().getUserId();

            duoPartnerIdByQuestId.put(invite.getQuest().getQuestId(), partnerId);
        }

        Set<Long> duoPartnerIds = new HashSet<>(duoPartnerIdByQuestId.values());

        Set<String> duoPartnerCompletedKeys = new HashSet<>();

        if (!duoPartnerIds.isEmpty()) {
            for (UserQuest partnerQuest
                    : userQuestRepository
                    .findByQuest_QuestIdInAndUser_UserIdInAndIsCompletedTrueOrderByCompletedAtAsc(
                            duoPartnerIdByQuestId.keySet(), duoPartnerIds
                    )) {

                duoPartnerCompletedKeys.add(
                        partnerQuest.getQuest().getQuestId()
                                + ":" + partnerQuest.getUser().getUserId()
                );
            }
        }

        List<ChallengeListResponse.ChallengeItem> items =
                visibleQuests.stream()

                        .map(quest -> {

                            Long creatorId =
                                    quest.getCreator() == null
                                            ? null
                                            : quest.getCreator().getUserId();

                            // 챌린지 카테고리 구분
                            String questCategory;

                            if (creatorId == null) {
                                questCategory = "DEFAULT";
                            } else if (creatorId.equals(userId)) {
                                questCategory = "MINE";
                            } else if (followingIds.contains(creatorId)) {
                                questCategory = "FOLLOWING";
                            } else {
                                questCategory = "OTHER";
                            }

                            // 현재 사용자의 달성 여부
                            boolean completed =
                                    userQuestRepository
                                            .findByUser_UserIdAndQuest_QuestId(
                                                    userId,
                                                    quest.getQuestId()
                                            )
                                            .map(userQuest ->
                                                    Boolean.TRUE.equals(
                                                            userQuest.getIsCompleted()
                                                    )
                                            )
                                            .orElse(false);

                            // 전체 달성 인원
                            long completedCount =
                                    userQuestRepository
                                            .countByQuest_QuestIdAndIsCompletedTrue(
                                                    quest.getQuestId()
                                            );

                            // 차수 진행 현황
                            int totalSteps = (int) Math.max(1,
                                    questStepRepository.countByQuest_QuestId(
                                            quest.getQuestId()
                                    ));

                            int completedSteps = completed
                                    ? totalSteps
                                    : (int) Math.min(totalSteps,
                                            userQuestStepRepository
                                                    .countByUserIdAndQuestId(
                                                            userId,
                                                            quest.getQuestId()
                                                    ));

                            Long duoPartnerId =
                                    duoPartnerIdByQuestId.get(quest.getQuestId());

                            boolean isDuo = duoPartnerId != null;

                            boolean duoPartnerCompleted = isDuo
                                    && duoPartnerCompletedKeys.contains(
                                            quest.getQuestId() + ":" + duoPartnerId
                                    );

                            return new ChallengeListResponse.ChallengeItem(
                                    quest.getQuestId(),
                                    quest.getTitle(),
                                    quest.getRegionName(),
                                    questCategory,
                                    quest.getBadgeImageUrl(),
                                    completed,
                                    quest.getTargetLatitude(),
                                    quest.getTargetLongitude(),
                                    completedCount,
                                    creatorId,
                                    quest.getQuestType(),
                                    totalSteps,
                                    completedSteps,
                                    isDuo,
                                    duoPartnerCompleted
                            );
                        })

                        // 카테고리 필터
                        .filter(item ->
                                category == null
                                        || category.isBlank()
                                        || category.equalsIgnoreCase("ALL")
                                        || category.equalsIgnoreCase(item.category())
                        )

                        // 달성 상태 필터
                        .filter(item ->
                                isCompleted == null
                                        || isCompleted == item.isCompleted()
                        )

                        .toList();

        return new ChallengeListResponse(items.size(), items);
    }

    @Transactional(readOnly = true)
    public ChallengeDetailResponse getChallengeDetail(Long challengeId) {

        Quest quest = questRepository.findById(challengeId)
                .filter(q -> q.getDeletedAt() == null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "챌린지를 찾을 수 없습니다."
                ));

        return new ChallengeDetailResponse(
                quest.getQuestId(),
                quest.getTitle(),
                quest.getDescription(),
                quest.getRegionName(),
                quest.getTargetLatitude(),
                quest.getTargetLongitude(),
                quest.getTargetRadius(),
                new ChallengeDetailResponse.RewardBadge(
                        null,
                        null,
                        quest.getBadgeImageUrl()
                ),
                null,
                null
        );
    }

    @Transactional(readOnly = true)
    public VerifyLocationResponse verifyLocation(
            Long challengeId,
            VerifyLocationRequest request
    ) {
        Quest quest = questRepository.findById(challengeId)
                .filter(q -> q.getDeletedAt() == null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "챌린지를 찾을 수 없습니다."
                ));

        double distance = GeoUtils.distanceMeters(
                request.latitude(),
                request.longitude(),
                quest.getTargetLatitude().doubleValue(),
                quest.getTargetLongitude().doubleValue()
        );

        int radius = quest.getTargetRadius();
        boolean verified = distance <= radius;

        return new VerifyLocationResponse(verified, distance, radius);
    }

}
