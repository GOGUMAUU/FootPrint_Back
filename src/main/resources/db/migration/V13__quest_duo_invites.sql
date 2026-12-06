-- 친구와 함께하는 듀오 챌린지 초대
CREATE TABLE quest_duo_invites (
    invite_id BIGINT NOT NULL AUTO_INCREMENT,
    quest_id BIGINT NOT NULL,
    inviter_id BIGINT NOT NULL,
    invitee_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at DATETIME(6) NOT NULL,
    responded_at DATETIME(6) DEFAULT NULL,

    PRIMARY KEY (invite_id),

    CONSTRAINT fk_duo_invite_quest
        FOREIGN KEY (quest_id)
        REFERENCES quests (quest_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_duo_invite_inviter
        FOREIGN KEY (inviter_id)
        REFERENCES users (user_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_duo_invite_invitee
        FOREIGN KEY (invitee_id)
        REFERENCES users (user_id)
        ON DELETE CASCADE

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;

CREATE INDEX ix_duo_invite_invitee_status
    ON quest_duo_invites (invitee_id, status);

CREATE INDEX ix_duo_invite_quest_status
    ON quest_duo_invites (quest_id, status);
