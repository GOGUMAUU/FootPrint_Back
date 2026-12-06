package com.example.footprint.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.footprint.dto.DuoChallengeDtos;
import com.example.footprint.entity.DuoInviteStatus;
import com.example.footprint.entity.Quest;
import com.example.footprint.entity.QuestDuoInvite;
import com.example.footprint.entity.User;
import com.example.footprint.repository.BlockRepository;
import com.example.footprint.repository.FollowRepository;
import com.example.footprint.repository.QuestDuoInviteRepository;
import com.example.footprint.repository.QuestRepository;
import com.example.footprint.repository.UserQuestRepository;
import com.example.footprint.repository.UserRepository;
import com.example.footprint.security.CurrentUserProvider;

// 친구와 함께하는 듀오 챌린지 초대/수락/거절 및 진행 상태 조회
@Service
public class DuoChallengeService {

    private static final String FOLLOW_ACCEPTED = "ACCEPTED";

    private final QuestRepository questRepository;
    private final QuestDuoInviteRepository questDuoInviteRepository;
    private final UserQuestRepository userQuestRepository;
    private final UserRepository userRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final CurrentUserProvider currentUserProvider;

    public DuoChallengeService(
            QuestRepository questRepository,
            QuestDuoInviteRepository questDuoInviteRepository,
            UserQuestRepository userQuestRepository,
            UserRepository userRepository,
            FollowRepository followRepository,
            BlockRepository blockRepository,
            CurrentUserProvider currentUserProvider
    ) {
        this.questRepository = questRepository;
        this.questDuoInviteRepository = questDuoInviteRepository;
        this.userQuestRepository = userQuestRepository;
        this.userRepository = userRepository;
        this.followRepository = followRepository;
        this.blockRepository = blockRepository;
        this.currentUserProvider = currentUserProvider;
    }

    // 챌린지 상세 화면에서 보여줄 듀오 진행 상태
    @Transactional(readOnly = true)
    public DuoChallengeDtos.Status getStatus(Long questId) {

        Long userId = currentUserProvider.id();

        List<QuestDuoInvite> active =
                questDuoInviteRepository.findActiveForUser(questId, userId);

        if (active.isEmpty()) {
            return new DuoChallengeDtos.Status(
                    "NONE", null, null, null, null, false
            );
        }

        QuestDuoInvite invite = active.get(0);
        boolean isInviter = userId.equals(invite.getInviter().getUserId());
        User partner = isInviter ? invite.getInvitee() : invite.getInviter();

        if (invite.getStatus() == DuoInviteStatus.ACCEPTED) {

            boolean partnerCompleted = userQuestRepository
                    .findByUser_UserIdAndQuest_QuestId(
                            partner.getUserId(), questId
                    )
                    .map(uq -> Boolean.TRUE.equals(uq.getIsCompleted()))
                    .orElse(false);

            return new DuoChallengeDtos.Status(
                    "ACCEPTED",
                    invite.getInviteId(),
                    partner.getUserId(),
                    partner.getNickname(),
                    partner.getProfileImageUrl(),
                    partnerCompleted
            );
        }

        String state = isInviter ? "PENDING_SENT" : "PENDING_RECEIVED";

        return new DuoChallengeDtos.Status(
                state,
                invite.getInviteId(),
                partner.getUserId(),
                partner.getNickname(),
                partner.getProfileImageUrl(),
                false
        );
    }

    // 듀오 챌린지 초대 보내기 (맞팔로우한 친구에게만 가능)
    @Transactional
    public Long invite(Long questId, DuoChallengeDtos.InviteRequest request) {

        Long userId = currentUserProvider.id();

        if (request == null || request.inviteeId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "초대할 친구를 선택해 주세요."
            );
        }

        Long inviteeId = request.inviteeId();

        if (inviteeId.equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "자기 자신은 초대할 수 없어요."
            );
        }

        Quest quest = questRepository.findById(questId)
                .filter(q -> q.getDeletedAt() == null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "챌린지를 찾을 수 없습니다."
                ));

        User inviter = userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."
                ));

        User invitee = userRepository
                .findByUserIdAndDeletedAtIsNull(inviteeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "초대할 친구를 찾을 수 없습니다."
                ));

        if (blockRepository.between(userId, inviteeId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "초대할 수 없는 사용자예요."
            );
        }

        if (!isMutualFollow(userId, inviteeId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "맞팔로우한 친구에게만 듀오 초대를 보낼 수 있어요."
            );
        }

        boolean alreadyCompleted = userQuestRepository
                .findByUser_UserIdAndQuest_QuestId(userId, questId)
                .map(uq -> Boolean.TRUE.equals(uq.getIsCompleted()))
                .orElse(false);

        if (alreadyCompleted) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "이미 완료한 챌린지는 듀오로 초대할 수 없어요."
            );
        }

        if (questDuoInviteRepository
                .findActiveBetween(questId, userId, inviteeId)
                .isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "이미 진행 중인 듀오 초대가 있어요."
            );
        }

        QuestDuoInvite invite = QuestDuoInvite.builder()
                .quest(quest)
                .inviter(inviter)
                .invitee(invitee)
                .status(DuoInviteStatus.PENDING)
                .build();

        return questDuoInviteRepository.save(invite).getInviteId();
    }

    // 초대 수락
    @Transactional
    public void accept(Long inviteId) {
        QuestDuoInvite invite = findPendingInviteAsInvitee(inviteId);
        invite.setStatus(DuoInviteStatus.ACCEPTED);
        invite.setRespondedAt(LocalDateTime.now());
        questDuoInviteRepository.save(invite);
    }

    // 초대 거절
    @Transactional
    public void decline(Long inviteId) {
        QuestDuoInvite invite = findPendingInviteAsInvitee(inviteId);
        invite.setStatus(DuoInviteStatus.DECLINED);
        invite.setRespondedAt(LocalDateTime.now());
        questDuoInviteRepository.save(invite);
    }

    // 내가 보낸 초대 취소
    @Transactional
    public void cancel(Long inviteId) {

        Long userId = currentUserProvider.id();

        QuestDuoInvite invite = questDuoInviteRepository.findById(inviteId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "초대를 찾을 수 없습니다."
                ));

        if (!userId.equals(invite.getInviter().getUserId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "내가 보낸 초대만 취소할 수 있어요."
            );
        }

        if (invite.getStatus() != DuoInviteStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "이미 응답이 완료된 초대예요."
            );
        }

        invite.setStatus(DuoInviteStatus.CANCELED);
        invite.setRespondedAt(LocalDateTime.now());
        questDuoInviteRepository.save(invite);
    }

    // 내가 받은, 아직 응답하지 않은 초대 목록
    @Transactional(readOnly = true)
    public DuoChallengeDtos.InviteList listReceivedInvites() {

        Long userId = currentUserProvider.id();

        List<QuestDuoInvite> invites = questDuoInviteRepository
                .findByInvitee_UserIdAndStatusOrderByCreatedAtDesc(
                        userId, DuoInviteStatus.PENDING
                );

        List<DuoChallengeDtos.InviteItem> items = invites.stream()
                .map(invite -> new DuoChallengeDtos.InviteItem(
                        invite.getInviteId(),
                        invite.getQuest().getQuestId(),
                        invite.getQuest().getTitle(),
                        invite.getQuest().getBadgeImageUrl(),
                        invite.getInviter().getUserId(),
                        invite.getInviter().getNickname(),
                        invite.getInviter().getProfileImageUrl(),
                        invite.getCreatedAt()
                ))
                .toList();

        return new DuoChallengeDtos.InviteList(items.size(), items);
    }

    // 둘 다 완료해서 보여줄 "듀오 챌린지 성공" 축하 팝업 조회 (챌린지 목록 화면 진입 시 한 번만)
    @Transactional(readOnly = true)
    public DuoChallengeDtos.Celebration getPendingCelebration() {

        Long userId = currentUserProvider.id();

        List<QuestDuoInvite> candidates =
                questDuoInviteRepository.findUncelebratedAcceptedForUser(userId);

        for (QuestDuoInvite invite : candidates) {

            Long questId = invite.getQuest().getQuestId();
            boolean isInviter = userId.equals(invite.getInviter().getUserId());
            User partner = isInviter ? invite.getInvitee() : invite.getInviter();

            boolean myCompleted = userQuestRepository
                    .findByUser_UserIdAndQuest_QuestId(userId, questId)
                    .map(uq -> Boolean.TRUE.equals(uq.getIsCompleted()))
                    .orElse(false);

            if (!myCompleted) {
                continue;
            }

            boolean partnerCompleted = userQuestRepository
                    .findByUser_UserIdAndQuest_QuestId(partner.getUserId(), questId)
                    .map(uq -> Boolean.TRUE.equals(uq.getIsCompleted()))
                    .orElse(false);

            if (!partnerCompleted) {
                continue;
            }

            return new DuoChallengeDtos.Celebration(
                    true,
                    invite.getInviteId(),
                    questId,
                    invite.getQuest().getTitle(),
                    invite.getQuest().getBadgeImageUrl(),
                    partner.getNickname()
            );
        }

        return new DuoChallengeDtos.Celebration(
                false, null, null, null, null, null
        );
    }

    // 축하 팝업을 확인했음을 기록 (다음부터는 같은 팝업이 다시 뜨지 않도록)
    @Transactional
    public void acknowledgeCelebration(Long inviteId) {

        Long userId = currentUserProvider.id();

        QuestDuoInvite invite = questDuoInviteRepository.findById(inviteId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "초대를 찾을 수 없습니다."
                ));

        if (userId.equals(invite.getInviter().getUserId())) {
            invite.setInviterCelebrated(true);
        } else if (userId.equals(invite.getInvitee().getUserId())) {
            invite.setInviteeCelebrated(true);
        } else {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "접근 권한이 없어요."
            );
        }

        questDuoInviteRepository.save(invite);
    }

    // ===== 내부 메서드 =====

    private QuestDuoInvite findPendingInviteAsInvitee(Long inviteId) {

        Long userId = currentUserProvider.id();

        QuestDuoInvite invite = questDuoInviteRepository.findById(inviteId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "초대를 찾을 수 없습니다."
                ));

        if (!userId.equals(invite.getInvitee().getUserId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "내가 받은 초대만 응답할 수 있어요."
            );
        }

        if (invite.getStatus() != DuoInviteStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "이미 응답한 초대예요."
            );
        }

        return invite;
    }

    private boolean isMutualFollow(Long a, Long b) {
        return followRepository
                .existsByFollower_UserIdAndFollowing_UserIdAndStatus(
                        a, b, FOLLOW_ACCEPTED
                )
                && followRepository
                .existsByFollower_UserIdAndFollowing_UserIdAndStatus(
                        b, a, FOLLOW_ACCEPTED
                );
    }
}
