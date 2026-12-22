-- 후기: 길, 장소 추천 글, 자유게시판 글 하나에 달린다(자유게시판 글에서는 댓글). 대상이 지워지면 함께 지워진다
-- course_id, post_id, free_post_id 중 하나만 값이 있다. MySQL은 ON DELETE CASCADE가 걸린 컬럼에 CHECK를 둘 수 없어 서버가 확인한다
CREATE TABLE IF NOT EXISTS comment (
  comment_id BIGINT       NOT NULL AUTO_INCREMENT,
  member_id  BIGINT       NOT NULL COMMENT '작성자',
  course_id  BIGINT       NULL COMMENT '길의 후기일 때',
  post_id    BIGINT       NULL COMMENT '장소 추천 글의 후기일 때',
  free_post_id BIGINT     NULL COMMENT '자유게시판 글의 댓글일 때',
  content    VARCHAR(500) NOT NULL,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (comment_id),
  KEY idx_comment_course (course_id, created_at),
  KEY idx_comment_post (post_id, created_at),
  KEY idx_comment_free_post (free_post_id, created_at),
  KEY idx_comment_member (member_id),
  CONSTRAINT fk_comment_member FOREIGN KEY (member_id) REFERENCES member (member_id),
  CONSTRAINT fk_comment_course FOREIGN KEY (course_id) REFERENCES course (course_id) ON DELETE CASCADE,
  CONSTRAINT fk_comment_post FOREIGN KEY (post_id) REFERENCES place_post (post_id) ON DELETE CASCADE,
  CONSTRAINT fk_comment_free_post FOREIGN KEY (free_post_id) REFERENCES free_post (free_post_id) ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='후기';
