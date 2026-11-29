
package com.example.footprint.controller;

import com.example.footprint.dto.ChallengeDetailResponse;
import com.example.footprint.dto.ChallengeListResponse;
import com.example.footprint.service.ChallengeService;
import com.example.footprint.dto.VerifyLocationRequest;
import com.example.footprint.dto.VerifyLocationResponse;
import com.example.footprint.dto.ChallengeSubmissionRequest;
import com.example.footprint.dto.ChallengeSubmissionResponse;
import com.example.footprint.service.ChallengeSubmissionService;
import com.example.footprint.entity.QuestType;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.example.footprint.dto.CreateChallengeRequest;
import com.example.footprint.dto.ChallengeStepDtos;
import com.example.footprint.service.ChallengeStepService;
import com.example.footprint.dto.CreateChallengeResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@RestController
@RequestMapping("/api/challenges")
public class ChallengeController {

    private final ChallengeService challengeService;
    private final ChallengeSubmissionService submissionService;
    private final ChallengeStepService challengeStepService;

    public ChallengeController(
            ChallengeService challengeService,
            ChallengeSubmissionService submissionService,
            ChallengeStepService challengeStepService
    ) {
        this.challengeService = challengeService;
        this.submissionService = submissionService;
        this.challengeStepService = challengeStepService;
    }
    @GetMapping
    public ChallengeListResponse getChallenges(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) QuestType questType,
            @RequestParam(required = false) Boolean isCompleted,
            @RequestParam(required = false) String keyword
    ) {
        return challengeService.getAllChallenges(
                category,
                region,
                questType,
                isCompleted,
                keyword
        );
    }
    // 챌린지 상세 (차수별 정보 및 내 인증 현황 포함)
    @GetMapping("/{challengeId}")
    public ChallengeStepDtos.Detail getChallengeDetail(
            @PathVariable Long challengeId) {
        return challengeStepService.getDetail(challengeId);
    }

    // 해당 차수를 인증할 수 있는 내 방명록 목록
    @GetMapping("/{challengeId}/steps/{stepId}/guestbooks")
    public ChallengeStepDtos.GuestbookCandidates getStepGuestbooks(
            @PathVariable Long challengeId,
            @PathVariable Long stepId
    ) {
        return challengeStepService.getCandidates(challengeId, stepId);
    }

    // 챌린지 삭제 (만든 사람만)
    @DeleteMapping("/{challengeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteChallenge(@PathVariable Long challengeId) {
        challengeStepService.delete(challengeId);
    }

    // 방명록으로 차수 인증
    @PostMapping("/{challengeId}/steps/{stepId}/verify")
    public ChallengeStepDtos.VerifyResponse verifyStep(
            @PathVariable Long challengeId,
            @PathVariable Long stepId,
            @RequestBody ChallengeStepDtos.VerifyRequest request
    ) {
        return challengeStepService.verify(challengeId, stepId, request);
    }
    @PostMapping("/{challengeId}/verify-location")
    public VerifyLocationResponse verifyLocation(
            @PathVariable Long challengeId,
            @RequestBody VerifyLocationRequest request
    ) {
        return challengeService.verifyLocation(challengeId, request);
    }
    @PostMapping("/{challengeId}/submissions")
    public ChallengeSubmissionResponse submitChallenge(
            @PathVariable Long challengeId,
            @RequestBody ChallengeSubmissionRequest request
    ) {
        return submissionService.submit(challengeId, request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreateChallengeResponse createChallenge(
            @RequestBody CreateChallengeRequest request
    ) {
        Long challengeId = challengeService.createChallenge(request);

        return new CreateChallengeResponse(challengeId);
    }
}
