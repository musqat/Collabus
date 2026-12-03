-- 마감 임박 알림을 보낸 Todo 와 담당자 한 쌍. 같은 쌍은 한 번만 들어감
CREATE TABLE sent_todo_deadline_reminders (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    todo_id    BIGINT      NOT NULL,
    user_id    BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sent_todo_deadline_reminders (todo_id, user_id),
    KEY idx_sent_todo_deadline_reminders_user (user_id),
    CONSTRAINT fk_sent_todo_deadline_reminders_todo FOREIGN KEY (todo_id) REFERENCES todos (id) ON DELETE CASCADE,
    CONSTRAINT fk_sent_todo_deadline_reminders_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- 이미 나간 마감 임박 알림을 보낸 기록으로 옮김
INSERT IGNORE INTO sent_todo_deadline_reminders (todo_id, user_id, created_at)
SELECT n.related_entity_id, n.user_id, NOW(6)
FROM notifications n
         JOIN todos t ON t.id = n.related_entity_id
WHERE n.type = 'TODO_DEADLINE_APPROACHING';
