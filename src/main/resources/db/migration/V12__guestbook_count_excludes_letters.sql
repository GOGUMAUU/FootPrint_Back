-- 프로필 방명록 수에서 편지 제외 (편지는 받는 사람만 보는 글)
UPDATE users u
SET guestbook_count = (
    SELECT COUNT(*) FROM guestbooks g
    WHERE g.user_id = u.user_id
      AND (g.visibility IS NULL OR g.visibility <> 'LETTER')
);
