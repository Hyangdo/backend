-- MySQL 8.0.16+ / 기존 테이블과 데이터는 유지한다. 구조 변경은 별도 마이그레이션으로 적용한다.

-- region · 지역
CREATE TABLE IF NOT EXISTS `region` (
    `region_code` CHAR(5) NOT NULL,
    `sido_name` VARCHAR(20) NOT NULL,
    `sigungu_name` VARCHAR(30) NOT NULL,
    `population` INT NOT NULL,
    `center_lat` DECIMAL(9,6) NOT NULL,
    `center_lng` DECIMAL(9,6) NOT NULL,
    PRIMARY KEY (region_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- member · 회원
CREATE TABLE IF NOT EXISTS `member` (
    `member_id` BIGINT NOT NULL AUTO_INCREMENT,
    `login_id` VARCHAR(30) NOT NULL UNIQUE,
    `password_hash` VARCHAR(100) NOT NULL,
    `nickname` VARCHAR(30) NOT NULL,
    `region_code` CHAR(5) NULL,
    `role` ENUM('USER', 'ADMIN') NOT NULL DEFAULT 'USER',
    `status` ENUM('ACTIVE', 'WITHDRAWN') NOT NULL DEFAULT 'ACTIVE',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `withdrawn_at` DATETIME NULL,
    PRIMARY KEY (member_id),
    FOREIGN KEY (region_code) REFERENCES `region` (region_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- public_place · 공공 장소
CREATE TABLE IF NOT EXISTS `public_place` (
    `place_id` BIGINT NOT NULL AUTO_INCREMENT,
    `region_code` CHAR(5) NOT NULL,
    `source` ENUM('TOUR', 'MARKET') NOT NULL,
    `source_ref` VARCHAR(50) NOT NULL,
    `category` ENUM('ATTRACTION', 'FOOD', 'SPECIALTY') NOT NULL,
    `name` VARCHAR(100) NOT NULL,
    `address` VARCHAR(200) NULL,
    `image_url` VARCHAR(500) NULL,
    `lat` DECIMAL(9,6) NOT NULL,
    `lng` DECIMAL(9,6) NOT NULL,
    PRIMARY KEY (place_id),
    UNIQUE KEY uk_place_source (source, source_ref),
    INDEX idx_place_region_category (region_code, category),
    INDEX idx_place_region_name (region_code, name),
    FOREIGN KEY (region_code) REFERENCES `region` (region_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- brag_post · 지역 자랑 글
CREATE TABLE IF NOT EXISTS `brag_post` (
    `post_id` BIGINT NOT NULL AUTO_INCREMENT,
    `member_id` BIGINT NOT NULL,
    `region_code` CHAR(5) NOT NULL,
    `category` ENUM('ATTRACTION', 'FOOD', 'SPECIALTY') NOT NULL,
    `title` VARCHAR(100) NOT NULL,
    `content` TEXT NOT NULL,
    `public_place_id` BIGINT NULL,
    `place_name` VARCHAR(100) NULL,
    `lat` DECIMAL(9,6) NULL,
    `lng` DECIMAL(9,6) NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (post_id),
    INDEX idx_brag_region_category (region_code, category),
    INDEX idx_brag_member (member_id),
    FOREIGN KEY (member_id) REFERENCES `member` (member_id),
    FOREIGN KEY (region_code) REFERENCES `region` (region_code),
    FOREIGN KEY (public_place_id) REFERENCES `public_place` (place_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- post_like · 좋아요
CREATE TABLE IF NOT EXISTS `post_like` (
    `post_id` BIGINT NOT NULL,
    `member_id` BIGINT NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (post_id, member_id),
    FOREIGN KEY (post_id) REFERENCES `brag_post` (post_id) ON DELETE CASCADE,
    FOREIGN KEY (member_id) REFERENCES `member` (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- post_view · 조회 기록
CREATE TABLE IF NOT EXISTS `post_view` (
    `view_id` BIGINT NOT NULL AUTO_INCREMENT,
    `post_id` BIGINT NOT NULL,
    `member_id` BIGINT NULL,
    `viewer_key` VARCHAR(40) NOT NULL,
    `view_date` DATE NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (view_id),
    UNIQUE KEY uk_view_daily (post_id, viewer_key, view_date),
    INDEX idx_view_date_post (view_date, post_id),
    FOREIGN KEY (post_id) REFERENCES `brag_post` (post_id) ON DELETE CASCADE,
    FOREIGN KEY (member_id) REFERENCES `member` (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- course_post · 길 추천 게시글
CREATE TABLE IF NOT EXISTS `course_post` (
    `course_post_id` BIGINT NOT NULL AUTO_INCREMENT,
    `member_id` BIGINT NOT NULL,
    `title` VARCHAR(100) NOT NULL,
    `content` TEXT NOT NULL,
    `course_name` VARCHAR(50) NOT NULL,
    `region_code` CHAR(5) NOT NULL,
    `place_count` TINYINT NOT NULL,
    `course_json` JSON NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (course_post_id),
    CHECK (place_count BETWEEN 1 AND 30),
    INDEX idx_course_region_created (region_code, created_at),
    FOREIGN KEY (member_id) REFERENCES `member` (member_id),
    FOREIGN KEY (region_code) REFERENCES `region` (region_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- saved_course · 내 길
CREATE TABLE IF NOT EXISTS `saved_course` (
    `saved_course_id` BIGINT NOT NULL AUTO_INCREMENT,
    `member_id` BIGINT NOT NULL,
    `course_name` VARCHAR(50) NOT NULL,
    `region_code` CHAR(5) NOT NULL,
    `travel_date` DATE NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (saved_course_id),
    INDEX idx_course_member_travel (member_id, travel_date),
    FOREIGN KEY (member_id) REFERENCES `member` (member_id),
    FOREIGN KEY (region_code) REFERENCES `region` (region_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- saved_course_item · 내 길의 장소
CREATE TABLE IF NOT EXISTS `saved_course_item` (
    `item_id` BIGINT NOT NULL AUTO_INCREMENT,
    `saved_course_id` BIGINT NOT NULL,
    `visit_order` TINYINT NOT NULL,
    `name` VARCHAR(50) NOT NULL,
    `category` ENUM('ATTRACTION', 'FOOD', 'SPECIALTY') NOT NULL,
    `lat` DECIMAL(9,6) NOT NULL,
    `lng` DECIMAL(9,6) NOT NULL,
    PRIMARY KEY (item_id),
    UNIQUE KEY uk_item_order (saved_course_id, visit_order),
    CHECK (visit_order BETWEEN 1 AND 30),
    FOREIGN KEY (saved_course_id) REFERENCES `saved_course` (saved_course_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- free_post · 자유게시판 글
CREATE TABLE IF NOT EXISTS `free_post` (
    `free_post_id` BIGINT NOT NULL AUTO_INCREMENT,
    `member_id` BIGINT NOT NULL,
    `region_code` CHAR(5) NOT NULL,
    `title` VARCHAR(100) NOT NULL,
    `content` TEXT NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (free_post_id),
    INDEX idx_free_region_created (region_code, created_at),
    FOREIGN KEY (member_id) REFERENCES `member` (member_id),
    FOREIGN KEY (region_code) REFERENCES `region` (region_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- notice · 공지사항
CREATE TABLE IF NOT EXISTS `notice` (
    `notice_id` BIGINT NOT NULL AUTO_INCREMENT,
    `member_id` BIGINT NOT NULL,
    `title` VARCHAR(100) NOT NULL,
    `content` TEXT NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (notice_id),
    FOREIGN KEY (member_id) REFERENCES `member` (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
