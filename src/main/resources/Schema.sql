-- MySQL 8.0.16+ / 기존 테이블과 데이터는 유지한다. 구조 변경은 별도 마이그레이션으로 적용한다.
-- 길은 course.sql, 장소 추천 글은 place_post.sql, 자유게시판과 공지는 board.sql에 있다.

-- member · 회원
CREATE TABLE IF NOT EXISTS `member` (
    `member_id` BIGINT NOT NULL AUTO_INCREMENT,
    `login_id` VARCHAR(30) NOT NULL UNIQUE,
    `password_hash` VARCHAR(100) NOT NULL,
    `nickname` VARCHAR(30) NOT NULL,
    `role` ENUM('USER', 'ADMIN') NOT NULL DEFAULT 'USER',
    `status` ENUM('ACTIVE', 'WITHDRAWN') NOT NULL DEFAULT 'ACTIVE',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `withdrawn_at` DATETIME NULL,
    PRIMARY KEY (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
