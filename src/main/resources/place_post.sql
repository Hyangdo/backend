-- 장소 추천 글: 명소, 맛집, 특산물을 지도 위치와 함께 소개한다
CREATE TABLE IF NOT EXISTS place_post (
  post_id    BIGINT       NOT NULL AUTO_INCREMENT,
  member_id  BIGINT       NOT NULL COMMENT '작성자',
  sido_code  CHAR(2)      NOT NULL,
  category   ENUM('ATTRACTION','FOOD','SPECIALTY') NOT NULL COMMENT '명소, 맛집, 특산물',
  title      VARCHAR(100) NOT NULL,
  content    TEXT         NOT NULL COMMENT '소개 내용',
  place_name VARCHAR(50)  NOT NULL COMMENT '특산물은 판매처 이름',
  lat        DECIMAL(9,6) NOT NULL,
  lng        DECIMAL(9,6) NOT NULL,
  image_url  VARCHAR(500) NULL COMMENT '대표 사진 주소. 저장할 때 한국관광공사 TourAPI에서 찾는다',
  view_count INT          NOT NULL DEFAULT 0,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (post_id),
  KEY idx_place_post_list (sido_code, category, created_at),
  KEY idx_place_post_member (member_id),
  CONSTRAINT fk_place_post_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE=InnoDB COMMENT='장소 추천 글';

-- 좋아요: 복합 기본키로 한 회원이 한 글에 한 번만 누른다. 취소하면 행을 지운다
CREATE TABLE IF NOT EXISTS place_post_like (
  post_id    BIGINT   NOT NULL,
  member_id  BIGINT   NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (post_id, member_id),
  KEY idx_place_post_like_member (member_id),
  CONSTRAINT fk_place_post_like_post FOREIGN KEY (post_id) REFERENCES place_post (post_id)
    ON DELETE CASCADE,
  CONSTRAINT fk_place_post_like_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE=InnoDB COMMENT='장소 추천 글 좋아요';
