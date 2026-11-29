-- 공개 데모 방문자마다 따로 만드는 샌드박스와 거기에 속한 사용자 표시
CREATE TABLE demo_sandboxes (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_demo_sandboxes_expires (expires_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

ALTER TABLE users
    ADD COLUMN sandbox_id BIGINT NULL,
    ADD CONSTRAINT fk_users_sandbox FOREIGN KEY (sandbox_id) REFERENCES demo_sandboxes (id);
