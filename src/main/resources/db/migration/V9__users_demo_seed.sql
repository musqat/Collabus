-- 시드 데이터로 넣은 공유 데모 계정 표시
ALTER TABLE users
    ADD COLUMN demo_seed BIT(1) NOT NULL DEFAULT b'0';

UPDATE users
SET demo_seed = b'1'
WHERE email IN ('admin@collabus.com', 'user1@test.com', 'user2@test.com', 'user3@test.com',
                'user4@test.com', 'user5@test.com', 'user6@test.com', 'user7@test.com',
                'user8@test.com', 'user9@test.com', 'user10@test.com');
