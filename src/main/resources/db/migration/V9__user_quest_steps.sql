-- 사용자별 챌린지 차수 인증 기록 (방명록 기반 인증)
CREATE TABLE user_quest_steps (
    user_quest_step_id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    quest_id BIGINT NOT NULL,
    step_id BIGINT NOT NULL,
    guestbook_id BIGINT DEFAULT NULL,
    completed_at DATETIME(6) NOT NULL,

    PRIMARY KEY (user_quest_step_id),

    -- 같은 차수 중복 인증 방지
    CONSTRAINT uq_user_quest_step
        UNIQUE (user_id, step_id),

    CONSTRAINT fk_user_quest_step_user
        FOREIGN KEY (user_id)
        REFERENCES users (user_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_user_quest_step_quest
        FOREIGN KEY (quest_id)
        REFERENCES quests (quest_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_user_quest_step_step
        FOREIGN KEY (step_id)
        REFERENCES quest_steps (step_id)
        ON DELETE CASCADE,

    -- 인증에 사용한 방명록이 삭제되어도 인증 기록은 유지
    CONSTRAINT fk_user_quest_step_guestbook
        FOREIGN KEY (guestbook_id)
        REFERENCES guestbooks (guestbook_id)
        ON DELETE SET NULL

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;

CREATE INDEX ix_user_quest_steps_user_quest
    ON user_quest_steps (user_id, quest_id);
