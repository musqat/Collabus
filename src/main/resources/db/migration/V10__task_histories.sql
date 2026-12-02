-- Task 와 딸린 Todo 의 변경 이력. Task 를 지우면 함께 지움
CREATE TABLE task_histories (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    task_id      BIGINT       NOT NULL,
    actor_id     BIGINT       DEFAULT NULL,
    type         ENUM('TASK_TITLE_CHANGED','TASK_DESCRIPTION_CHANGED','TASK_DUE_DATE_CHANGED','TASK_MANAGER_CHANGED','MEMBER_ADDED','MEMBER_REMOVED','TODO_CREATED','TODO_DELETED','TODO_TITLE_CHANGED','TODO_DUE_DATE_CHANGED','TODO_ASSIGNEE_CHANGED','TODO_REVIEW_REQUESTED','TODO_CONFIRMED') NOT NULL,
    target       VARCHAR(255) DEFAULT NULL,
    before_value VARCHAR(255) DEFAULT NULL,
    after_value  VARCHAR(255) DEFAULT NULL,
    created_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_task_histories_task (task_id, id),
    CONSTRAINT fk_task_histories_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE CASCADE,
    CONSTRAINT fk_task_histories_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
