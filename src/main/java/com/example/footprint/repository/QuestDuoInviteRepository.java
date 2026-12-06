package com.example.footprint.repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.footprint.entity.DuoInviteStatus;
import com.example.footprint.entity.QuestDuoInvite;

public interface QuestDuoInviteRepository extends JpaRepository<QuestDuoInvite, Long> {

    // 이 챌린지에서 두 사용자 사이에 이미 진행 중(PENDING/ACCEPTED)인 초대가 있는지 확인
    @Query("select d from QuestDuoInvite d "
            + "where d.quest.questId = :questId "
            + "and d.status in (com.example.footprint.entity.DuoInviteStatus.PENDING, "
            + "com.example.footprint.entity.DuoInviteStatus.ACCEPTED) "
            + "and ((d.inviter.userId = :userA and d.invitee.userId = :userB) "
            + "or (d.inviter.userId = :userB and d.invitee.userId = :userA))")
    Optional<QuestDuoInvite> findActiveBetween(
            @Param("questId") Long questId,
            @Param("userA") Long userA,
            @Param("userB") Long userB
    );

    // 현재 사용자와 관련된(보냈거나 받은) 이 챌린지의 진행 중인 초대 (상세 화면 상태 표시용)
    @Query("select d from QuestDuoInvite d "
            + "where d.quest.questId = :questId "
            + "and d.status in (com.example.footprint.entity.DuoInviteStatus.PENDING, "
            + "com.example.footprint.entity.DuoInviteStatus.ACCEPTED) "
            + "and (d.inviter.userId = :userId or d.invitee.userId = :userId) "
            + "order by d.createdAt desc")
    List<QuestDuoInvite> findActiveForUser(
            @Param("questId") Long questId,
            @Param("userId") Long userId
    );

    // 내가 받은, 아직 응답하지 않은 초대 목록
    List<QuestDuoInvite> findByInvitee_UserIdAndStatusOrderByCreatedAtDesc(
            Long inviteeId,
            DuoInviteStatus status
    );

    // 여러 챌린지에 대해, 내가(파트너로서) 수락 완료한 듀오 페어링 조회 (배지 목록 계산용)
    @Query("select d from QuestDuoInvite d "
            + "where d.status = com.example.footprint.entity.DuoInviteStatus.ACCEPTED "
            + "and d.quest.questId in :questIds "
            + "and (d.inviter.userId = :userId or d.invitee.userId = :userId)")
    List<QuestDuoInvite> findAcceptedByQuestIdsAndUser(
            @Param("questIds") Set<Long> questIds,
            @Param("userId") Long userId
    );

    // 둘 다 완료했는지 확인해 볼 필요가 있는, 아직 축하 팝업을 보지 못한 내 듀오 수락 건들
    // (응답이 늦게 온 쪽부터 보여주도록 최근 순으로 정렬)
    @Query("select d from QuestDuoInvite d "
            + "where d.status = com.example.footprint.entity.DuoInviteStatus.ACCEPTED "
            + "and ((d.inviter.userId = :userId and d.inviterCelebrated = false) "
            + "or (d.invitee.userId = :userId and d.inviteeCelebrated = false)) "
            + "order by d.respondedAt desc")
    List<QuestDuoInvite> findUncelebratedAcceptedForUser(
            @Param("userId") Long userId
    );
}
