package com.example.footprint.entity;

// 듀오 챌린지 초대 상태
public enum DuoInviteStatus {
    PENDING,   // 응답 대기 중
    ACCEPTED,  // 수락함 (함께 진행 중)
    DECLINED,  // 거절함
    CANCELED   // 초대한 사람이 취소함
}
