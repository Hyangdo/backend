-- 길: 전체 공개한 길은 길 추천 게시판과 랭킹에 나온다
CREATE TABLE IF NOT EXISTS course (
  course_id  BIGINT       NOT NULL AUTO_INCREMENT,
  member_id  BIGINT       NOT NULL COMMENT '작성자',
  sido_code  CHAR(2)      NOT NULL,
  title      VARCHAR(100) NOT NULL,
  hashtags   VARCHAR(120) NULL COMMENT '공백으로 이어 붙인 태그. 5개까지',
  visibility ENUM('PRIVATE','PUBLIC') NOT NULL DEFAULT 'PUBLIC' COMMENT 'PRIVATE은 작성자만 본다',
  view_count INT          NOT NULL DEFAULT 0,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (course_id),
  KEY idx_course_list (visibility, sido_code, created_at),
  KEY idx_course_member (member_id),
  CONSTRAINT fk_course_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE=InnoDB COMMENT='길';

-- 길의 장소: 수정할 때는 모두 지우고 다시 넣는다
CREATE TABLE IF NOT EXISTS course_item (
  item_id      BIGINT       NOT NULL AUTO_INCREMENT,
  course_id    BIGINT       NOT NULL,
  day_no       TINYINT      NOT NULL COMMENT '일차 (1~7)',
  visit_order  TINYINT      NOT NULL COMMENT '그 일차 안의 방문 순서 (1부터)',
  place_name   VARCHAR(50)  NOT NULL,
  lat          DECIMAL(9,6) NOT NULL,
  lng          DECIMAL(9,6) NOT NULL,
  visit_time   TIME         NULL COMMENT '방문 예상 시간',
  stay_minutes SMALLINT     NULL COMMENT '예상 소요 시간(분)',
  memo         VARCHAR(500) NULL COMMENT '장소 설명',
  PRIMARY KEY (item_id),
  UNIQUE KEY uk_course_item_order (course_id, day_no, visit_order),
  CONSTRAINT fk_course_item_course FOREIGN KEY (course_id) REFERENCES course (course_id)
    ON DELETE CASCADE,
  CONSTRAINT ck_course_item_day CHECK (day_no BETWEEN 1 AND 7)
) ENGINE=InnoDB COMMENT='길의 장소';
-- 좋아요: 복합 기본키로 한 회원이 한 글에 한 번만 누른다. 취소하면 행을 지운다
CREATE TABLE IF NOT EXISTS course_like (
  course_id  BIGINT   NOT NULL,
  member_id  BIGINT   NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (course_id, member_id),
  KEY idx_course_like_member (member_id),
  CONSTRAINT fk_course_like_course FOREIGN KEY (course_id) REFERENCES course (course_id)
    ON DELETE CASCADE,
  CONSTRAINT fk_course_like_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE=InnoDB COMMENT='길 좋아요';
