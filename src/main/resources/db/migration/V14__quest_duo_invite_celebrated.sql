-- 듀오 챌린지를 둘 다 달성했을 때, 각자 챌린지 목록에서 축하 팝업을 이미 봤는지 여부
ALTER TABLE quest_duo_invites
    ADD COLUMN inviter_celebrated TINYINT(1) NOT NULL DEFAULT 0,
    ADD COLUMN invitee_celebrated TINYINT(1) NOT NULL DEFAULT 0;
