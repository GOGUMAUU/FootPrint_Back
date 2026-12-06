package com.example.footprint.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.footprint.dto.DuoChallengeDtos;
import com.example.footprint.service.DuoChallengeService;

@RestController
@RequestMapping("/api/challenges")
public class DuoChallengeController {

    private final DuoChallengeService duoChallengeService;

    public DuoChallengeController(DuoChallengeService duoChallengeService) {
        this.duoChallengeService = duoChallengeService;
    }

    // 챌린지 상세 화면용 듀오 진행 상태
    @GetMapping("/{challengeId}/duo/status")
    public DuoChallengeDtos.Status getDuoStatus(
            @PathVariable Long challengeId
    ) {
        return duoChallengeService.getStatus(challengeId);
    }

    // 맞팔로우한 친구에게 듀오 초대 보내기
    @PostMapping("/{challengeId}/duo/invite")
    @ResponseStatus(HttpStatus.CREATED)
    public void inviteDuo(
            @PathVariable Long challengeId,
            @RequestBody DuoChallengeDtos.InviteRequest request
    ) {
        duoChallengeService.invite(challengeId, request);
    }

    // 내가 받은 듀오 초대 목록
    @GetMapping("/duo/invites")
    public DuoChallengeDtos.InviteList getReceivedInvites() {
        return duoChallengeService.listReceivedInvites();
    }

    // 초대 수락
    @PostMapping("/duo/invites/{inviteId}/accept")
    public void acceptInvite(@PathVariable Long inviteId) {
        duoChallengeService.accept(inviteId);
    }

    // 초대 거절
    @PostMapping("/duo/invites/{inviteId}/decline")
    public void declineInvite(@PathVariable Long inviteId) {
        duoChallengeService.decline(inviteId);
    }

    // 내가 보낸 초대 취소
    @DeleteMapping("/duo/invites/{inviteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelInvite(@PathVariable Long inviteId) {
        duoChallengeService.cancel(inviteId);
    }

    // 둘 다 완료해서 보여줄 "듀오 챌린지 성공" 축하 팝업 (챌린지 목록 화면 진입 시 한 번만)
    @GetMapping("/duo/celebrations")
    public DuoChallengeDtos.Celebration getDuoCelebration() {
        return duoChallengeService.getPendingCelebration();
    }

    // 축하 팝업을 확인했음을 기록
    @PostMapping("/duo/celebrations/{inviteId}/ack")
    public void ackDuoCelebration(@PathVariable Long inviteId) {
        duoChallengeService.acknowledgeCelebration(inviteId);
    }
}
