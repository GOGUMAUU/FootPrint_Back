-- 챌린지 차수별 정보 테이블 생성
CREATE TABLE quest_steps (
    step_id BIGINT NOT NULL AUTO_INCREMENT,
    quest_id BIGINT NOT NULL,
    step_order INT NOT NULL,
    title VARCHAR(100) NOT NULL,
    place_name VARCHAR(255) DEFAULT NULL,
    address VARCHAR(255) DEFAULT NULL,
    target_latitude DECIMAL(10, 8) NOT NULL,
    target_longitude DECIMAL(11, 8) NOT NULL,
    target_radius INT NOT NULL DEFAULT 200,

    PRIMARY KEY (step_id),

    CONSTRAINT fk_quest_step_quest
        FOREIGN KEY (quest_id)
        REFERENCES quests (quest_id)
        ON DELETE CASCADE,

    CONSTRAINT uq_quest_step_order
        UNIQUE (quest_id, step_order),

    CONSTRAINT chk_quest_step_order
        CHECK (step_order BETWEEN 1 AND 5),

    CONSTRAINT chk_quest_step_latitude
        CHECK (target_latitude BETWEEN -90 AND 90),

    CONSTRAINT chk_quest_step_longitude
        CHECK (target_longitude BETWEEN -180 AND 180),

    CONSTRAINT chk_quest_step_radius
        CHECK (target_radius > 0)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- 기존 단일 챌린지의 인증 장소를
-- 신규 테이블의 1차 인증 장소로 복사
INSERT INTO quest_steps (
    quest_id,
    step_order,
    title,
    place_name,
    address,
    target_latitude,
    target_longitude,
    target_radius
)
SELECT
    quest_id,
    1,
    title,
    NULL,
    NULL,
    target_latitude,
    target_longitude,
    target_radius
FROM quests
WHERE quest_type = 'SINGLE';