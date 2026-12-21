-- 자유게시판 글
CREATE TABLE IF NOT EXISTS free_post (
  free_post_id BIGINT       NOT NULL AUTO_INCREMENT,
  member_id    BIGINT       NOT NULL COMMENT '작성자',
  sido_code    CHAR(2)      NOT NULL,
  title        VARCHAR(100) NOT NULL,
  content      TEXT         NOT NULL,
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (free_post_id),
  KEY idx_free_post_list (sido_code, created_at),
  KEY idx_free_post_member (member_id),
  CONSTRAINT fk_free_post_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE=InnoDB COMMENT='자유게시판 글';

-- 공지사항
CREATE TABLE IF NOT EXISTS notice (
  notice_id  BIGINT       NOT NULL AUTO_INCREMENT,
  member_id  BIGINT       NOT NULL COMMENT '게시한 운영자',
  title      VARCHAR(100) NOT NULL,
  content    TEXT         NOT NULL,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (notice_id),
  KEY idx_notice_member (member_id),
  CONSTRAINT fk_notice_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE=InnoDB COMMENT='공지사항';
