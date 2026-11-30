-- 사용자 챌린지 삭제 (숨김 처리)
-- 삭제된 챌린지는 목록·상세·인증에서 제외되지만,
-- 이미 달성한 사용자의 배지 기록은 유지됨
ALTER TABLE quests
    ADD COLUMN deleted_at DATETIME(6) NULL;
