package com.example.footprint.service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.footprint.dto.ChallengeStepDtos;
import com.example.footprint.entity.Guestbook;
import com.example.footprint.entity.Quest;
import com.example.footprint.entity.QuestStep;
import com.example.footprint.entity.User;
import com.example.footprint.entity.UserQuest;
import com.example.footprint.entity.UserQuestStep;
import com.example.footprint.repository.BlockRepository;
import com.example.footprint.repository.FollowRepository;
import com.example.footprint.repository.GuestbookRepository;
import com.example.footprint.repository.QuestRepository;
import com.example.footprint.repository.QuestStepRepository;
import com.example.footprint.repository.UserQuestRepository;
import com.example.footprint.repository.UserQuestStepRepository;
import com.example.footprint.repository.UserRepository;
import com.example.footprint.security.CurrentUserProvider;
import com.example.footprint.util.GeoUtils;

// 챌린지 상세 조회 및 방명록 기반 차수 인증
@Service
public class ChallengeStepService {

    private final QuestRepository questRepository;
    private final QuestStepRepository questStepRepository;
    private final UserQuestRepository userQuestRepository;
    private final UserQuestStepRepository userQuestStepRepository;
    private final GuestbookRepository guestbookRepository;
    private final UserRepository userRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final CurrentUserProvider currentUserProvider;

    public ChallengeStepService(
            QuestRepository questRepository,
            QuestStepRepository questStepRepository,
            UserQuestRepository userQuestRepository,
            UserQuestStepRepository userQuestStepRepository,
            GuestbookRepository guestbookRepository,
            UserRepository userRepository,
            FollowRepository followRepository,
            BlockRepository blockRepository,
            CurrentUserProvider currentUserProvider
    ) {
        this.questRepository = questRepository;
        this.questStepRepository = questStepRepository;
        this.userQuestRepository = userQuestRepository;
        this.userQuestStepRepository = userQuestStepRepository;
        this.guestbookRepository = guestbookRepository;
        this.userRepository = userRepository;
        this.followRepository = followRepository;
        this.blockRepository = blockRepository;
        this.currentUserProvider = currentUserProvider;
    }

    // 챌린지 상세 조회
    @Transactional(readOnly = true)
    public ChallengeStepDtos.Detail getDetail(Long challengeId) {

        Long userId = currentUserProvider.id();
        Set<Long> followingIds = followingIds(userId);
        Quest quest = findAccessibleQuest(challengeId, userId, followingIds);

        List<QuestStep> steps = questStepRepository
                .findByQuest_QuestIdOrderByStepOrderAsc(challengeId);

        Map<Long, UserQuestStep> records = userQuestStepRepository
                .findByUserIdAndQuestId(userId, challengeId)
                .stream()
                .collect(Collectors.toMap(
                        UserQuestStep::getStepId,
                        Function.identity(),
                        (a, b) -> a
                ));

        Optional<UserQuest> userQuest = completedUserQuest(userId, challengeId);
        boolean questCompleted = userQuest.isPresent();

        List<ChallengeStepDtos.Step> stepDtos = steps.stream()
                .map(step -> {
                    UserQuestStep record = records.get(step.getStepId());

                    // 기존 방식으로 전체 완료한 경우 모든 차수를 완료로 표시
                    boolean completed = record != null || questCompleted;

                    LocalDateTime completedAt = record != null
                            ? record.getCompletedAt()
                            : userQuest.map(UserQuest::getCompletedAt).orElse(null);

                    return new ChallengeStepDtos.Step(
                            step.getStepId(),
                            step.getStepOrder(),
                            step.getTitle(),
                            step.getPlaceName(),
                            step.getAddress(),
                            step.getTargetLatitude(),
                            step.getTargetLongitude(),
                            step.getTargetRadius(),
                            completed,
                            completedAt,
                            record == null ? null : record.getGuestbookId()
                    );
                })
                .toList();

        int totalSteps = stepDtos.size();
        int completedSteps = (int) stepDtos.stream()
                .filter(ChallengeStepDtos.Step::completed)
                .count();

        User creator = quest.getCreator();
        Long creatorId = creator == null ? null : creator.getUserId();

        return new ChallengeStepDtos.Detail(
                quest.getQuestId(),
                quest.getTitle(),
                quest.getDescription(),
                quest.getRegionName(),
                quest.getQuestType(),
                category(creatorId, userId, followingIds),
                creatorId,
                creator == null ? null : creator.getNickname(),
                quest.getBadgeImageUrl(),
                totalSteps,
                completedSteps,
                progressPercent(completedSteps, totalSteps),
                questCompleted,
                userQuest.map(UserQuest::getCompletedAt).orElse(null),
                userQuestRepository.countByQuest_QuestIdAndIsCompletedTrue(
                        challengeId
                ),
                stepDtos
        );
    }

    // 해당 차수를 인증할 수 있는 내 방명록 목록 (가까운 순)
    @Transactional(readOnly = true)
    public ChallengeStepDtos.GuestbookCandidates getCandidates(
            Long challengeId,
            Long stepId
    ) {
        Long userId = currentUserProvider.id();
        findAccessibleQuest(challengeId, userId, followingIds(userId));
        QuestStep step = findStep(challengeId, stepId);

        List<ChallengeStepDtos.GuestbookCandidate> candidates =
                guestbookRepository.findByUser_UserId(userId)
                        .stream()
                        .map(guestbook -> new ChallengeStepDtos.GuestbookCandidate(
                                guestbook.getGuestbookId(),
                                guestbook.getContent(),
                                guestbook.getLocationName(),
                                guestbook.getVisibility() == null
                                        ? null
                                        : guestbook.getVisibility().name(),
                                guestbook.getCreatedAt(),
                                distance(guestbook, step)
                        ))
                        .filter(c -> c.distanceMeters() <= step.getTargetRadius())
                        .sorted(Comparator.comparingDouble(
                                ChallengeStepDtos.GuestbookCandidate::distanceMeters
                        ))
                        .toList();

        return new ChallengeStepDtos.GuestbookCandidates(
                step.getStepId(),
                step.getTargetRadius(),
                candidates
        );
    }

    // 방명록으로 차수 인증
    @Transactional
    public ChallengeStepDtos.VerifyResponse verify(
            Long challengeId,
            Long stepId,
            ChallengeStepDtos.VerifyRequest request
    ) {
        Long userId = currentUserProvider.id();

        User user = userRepository
                .findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "사용자를 찾을 수 없습니다."
                ));

        Quest quest = findAccessibleQuest(
                challengeId, userId, followingIds(userId)
        );
        QuestStep step = findStep(challengeId, stepId);

        if (request == null || request.guestbookId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "인증할 방명록을 선택해 주세요."
            );
        }

        if (completedUserQuest(userId, challengeId).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "이미 달성한 챌린지예요."
            );
        }

        if (userQuestStepRepository.existsByUserIdAndStepId(userId, stepId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "이미 인증한 차수예요."
            );
        }

        Guestbook guestbook = guestbookRepository
                .findById(request.guestbookId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "방명록을 찾을 수 없습니다."
                ));

        // 내가 작성한 방명록만 사용 가능
        if (guestbook.getUser() == null
                || !userId.equals(guestbook.getUser().getUserId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "내가 작성한 방명록만 인증에 사용할 수 있어요."
            );
        }

        // 인증 반경 확인
        double distance = distance(guestbook, step);

        if (distance > step.getTargetRadius()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "인증 장소에서 " + step.getTargetRadius()
                            + "m 이내에 작성한 방명록만 사용할 수 있어요. (현재 "
                            + Math.round(distance) + "m)"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        userQuestStepRepository.saveAndFlush(UserQuestStep.builder()
                .userId(userId)
                .questId(challengeId)
                .stepId(stepId)
                .guestbookId(guestbook.getGuestbookId())
                .completedAt(now)
                .build());

        int totalSteps = (int) questStepRepository.countByQuest_QuestId(challengeId);
        int completedSteps = (int) userQuestStepRepository
                .countByUserIdAndQuestId(userId, challengeId);

        boolean challengeCompleted = completedSteps >= totalSteps;

        // 모든 차수 완료 시 챌린지 달성 처리 (배지 지급)
        if (challengeCompleted) {

            UserQuest userQuest = userQuestRepository
                    .findByUser_UserIdAndQuest_QuestId(userId, challengeId)
                    .orElseGet(() -> UserQuest.builder()
                            .user(user)
                            .quest(quest)
                            .build());

            userQuest.setIsCompleted(true);
            userQuest.setCompletedAt(now);
            userQuestRepository.save(userQuest);
        }

        return new ChallengeStepDtos.VerifyResponse(
                stepId,
                completedSteps,
                totalSteps,
                progressPercent(completedSteps, totalSteps),
                challengeCompleted,
                challengeCompleted ? quest.getBadgeImageUrl() : null
        );
    }

    // 챌린지 삭제 (만든 사람만, 숨김 처리)
    @Transactional
    public void delete(Long challengeId) {

        Long userId = currentUserProvider.id();

        Quest quest = questRepository.findById(challengeId)
                .filter(q -> q.getDeletedAt() == null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "챌린지를 찾을 수 없습니다."
                ));

        if (quest.getCreator() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "기본 챌린지는 삭제할 수 없어요."
            );
        }

        if (!userId.equals(quest.getCreator().getUserId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "내가 만든 챌린지만 삭제할 수 있어요."
            );
        }

        quest.setDeletedAt(LocalDateTime.now());
        questRepository.save(quest);
    }

    // ===== 내부 메서드 =====

    private Set<Long> followingIds(Long userId) {
        return new HashSet<>(followRepository.findAcceptedFollowingIds(userId));
    }

    // 목록 조회와 동일한 접근 권한 검증
    private Quest findAccessibleQuest(
            Long challengeId,
            Long userId,
            Set<Long> followingIds
    ) {
        Quest quest = questRepository.findById(challengeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "챌린지를 찾을 수 없습니다."
                ));

        // 삭제된 챌린지
        if (quest.getDeletedAt() != null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "삭제된 챌린지예요."
            );
        }

        User creator = quest.getCreator();

        if (creator == null) {
            return quest;
        }

        Long creatorId = creator.getUserId();

        boolean accessible;

        if (creator.getDeletedAt() != null) {
            accessible = false;
        } else if (userId.equals(creatorId)) {
            accessible = true;
        } else if (blockRepository.between(userId, creatorId)) {
            accessible = false;
        } else if (creator.isPrivateAccount()) {
            accessible = followingIds.contains(creatorId);
        } else {
            accessible = true;
        }

        if (!accessible) {
            // 존재 여부를 노출하지 않음
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "챌린지를 찾을 수 없습니다."
            );
        }

        return quest;
    }

    private QuestStep findStep(Long challengeId, Long stepId) {

        QuestStep step = questStepRepository.findById(stepId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "챌린지 차수를 찾을 수 없습니다."
                ));

        if (!step.getQuest().getQuestId().equals(challengeId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "챌린지 차수를 찾을 수 없습니다."
            );
        }

        return step;
    }

    private Optional<UserQuest> completedUserQuest(Long userId, Long questId) {
        return userQuestRepository
                .findByUser_UserIdAndQuest_QuestId(userId, questId)
                .filter(uq -> Boolean.TRUE.equals(uq.getIsCompleted()));
    }

    private static String category(
            Long creatorId,
            Long userId,
            Set<Long> followingIds
    ) {
        if (creatorId == null) {
            return "DEFAULT";
        }
        if (creatorId.equals(userId)) {
            return "MINE";
        }
        if (followingIds.contains(creatorId)) {
            return "FOLLOWING";
        }
        return "OTHER";
    }

    private static int progressPercent(int completed, int total) {
        if (total <= 0) {
            return 0;
        }
        return Math.min(100, completed * 100 / total);
    }

    private static double distance(Guestbook guestbook, QuestStep step) {
        return GeoUtils.distanceMeters(
                guestbook.getLatitude().doubleValue(),
                guestbook.getLongitude().doubleValue(),
                step.getTargetLatitude().doubleValue(),
                step.getTargetLongitude().doubleValue()
        );
    }
}
