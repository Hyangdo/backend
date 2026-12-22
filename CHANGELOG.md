# 백엔드 변경 이력

## 0.3.0-SNAPSHOT | 2026-12-23 | #48

- 자유게시판 글에 댓글을 달 수 있다. `GET·POST /api/free-posts/{id}/comments`를 추가했다. 요청·응답 형식과 규칙은 길·장소 추천 글의 후기와 같다(읽기는 누구나, 쓰기는 회원, 500자 이하). 지우기는 기존 `DELETE /api/comments/{id}`를 쓴다(작성자와 운영자).
- 글이 지워지면 댓글도 함께 지워진다.
- `comment.free_post_id` 컬럼을 추가했다. 기존 DB에는 아래 문장을 한 번 실행한다.

```sql
ALTER TABLE comment
  ADD COLUMN free_post_id BIGINT NULL COMMENT '자유게시판 글의 댓글일 때' AFTER post_id,
  ADD KEY idx_comment_free_post (free_post_id, created_at),
  ADD CONSTRAINT fk_comment_free_post FOREIGN KEY (free_post_id) REFERENCES free_post (free_post_id) ON DELETE CASCADE;
```

- 예시 데이터에 자유게시판 댓글 3건을 넣었다. `dev/seed.sql`을 다시 실행하면 채워진다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #46

- 길 목록·상세·수정 응답의 `items[]`에 대표 사진 `imageUrl`을 추가했다. 좌표가 같은 장소 추천 글의 사진을 읽어 오며, 그런 글이 없거나 그 글에 사진이 없으면 생략한다. TourAPI를 더 부르지 않고 테이블도 바꾸지 않는다.
- 장소 추천 글에서 담았거나 AI 추천으로 들어온 장소에는 사진이 붙는다. 지도에서 직접 찍거나 검색으로 담은 장소에는 없다. 등록·수정 요청 형식은 그대로다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #44

- 장소 추천 글에 대표 사진 `imageUrl`을 추가했다. 등록할 때, 그리고 수정으로 장소 이름이나 좌표가 바뀔 때 한국관광공사 TourAPI(국문 관광정보 서비스)의 키워드 검색으로 찾아 저장한다. 목록과 상세 응답에 들어가며, 못 찾은 글에는 없다.
- 좌표가 2km 안이고 이름이 같거나 그 이름으로 시작·끝나는 결과만 같은 장소로 본다. 숙박 시설은 뺀다. 동네 가게처럼 TourAPI에 없는 곳은 사진이 없다.
- 인증키는 환경 변수 `TOUR_API_KEY`로 준다. 키가 없거나 TourAPI가 실패해도 글 저장은 그대로 된다. 사진은 공공누리 1·3유형이라 화면에 출처(한국관광공사)를 표시한다.
- `place_post.image_url` 컬럼을 추가했다. 기존 DB에는 아래 문장을 한 번 실행한다.

```sql
ALTER TABLE place_post ADD COLUMN image_url VARCHAR(500) NULL COMMENT '대표 사진 주소. 저장할 때 한국관광공사 TourAPI에서 찾는다' AFTER lng;
```

- 예시 데이터의 장소 추천 글 42건 중 32건에 사진 주소를 넣었다. `dev/seed.sql`을 다시 실행하면 채워진다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #42

- 길, 장소 추천 글, 자유게시판 목록의 `sidoCode`가 쉼표로 이은 시·도 여러 개를 받는다(예: `sidoCode=11,28,41`). 표에 없는 코드가 있으면 400이다. 하나만 보내는 요청은 이전과 같다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #40

- AI 길 추천 지시문에 일차 수가 2 이상이면 장소를 일차별로 나누어 모든 일차에 한 곳 이상 넣으라는 규칙을 추가했다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #38

- 길 목록에 `placePostId` 쿼리를 추가했다. 그 장소 추천 글의 장소와 좌표가 같은 장소가 든 길만 준다.
- 장소 추천 글 초안 API `POST /api/ai/place-post-drafts`를 추가했다. 분류, 장소 이름, 특징(200자 이하)으로 제목(100자)과 소개 내용(1000자)을 만든다. 특징에 없는 사실은 지어내지 않게 지시한다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #36

- 길과 장소 추천 글의 후기 API를 추가했다. 목록(최신순)은 누구나, 작성은 회원, 삭제는 작성자와 운영자가 한다. 내용은 500자까지다.
- `comment` 테이블을 [comment.sql](src/main/resources/comment.sql)로 추가했다. 길이나 글을 지우면 후기도 함께 지워진다. 기존 개발 DB에는 이 파일을 한 번 적용한다.
- 예시 데이터에 후기 8건을 추가했다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #34

- 길과 장소 추천 글 목록에 `liked` 쿼리를 추가했다. `true`면 요청한 회원이 좋아요한 글만 준다. 로그인하지 않으면 401이다. 나만 보기인 남의 길은 나오지 않는다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #32

- AI 길 추천이 장소마다 방문 시간(`visitTime`, HH:mm)과 머무는 시간(`stayMinutes`, 분)을 제안한다. 형식에 맞지 않거나 1~600분을 벗어나면 null로 바꾼다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #30

- AI 길 추천 응답에 `title`(100자 이하, 없으면 null)과 `hashtags`(공백 없는 20자 이하, 5개 이하)를 추가했다. 규칙에 맞지 않는 제안은 버린다.
- 요청에 `previousItems`(선택, 30개 이하)를 추가했다. 있으면 AI가 그 길을 조건에 맞게 고친다. 없으면 이전과 같다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #28

- 시연과 개발용 예시 데이터 [dev/seed.sql](dev/seed.sql)을 추가했다. 애플리케이션이 자동으로 실행하지 않는다. 넣는 방법은 README에 있다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #26

- 개편 전 지역 API(`/api/regions*`, `/api/public-places`)와 `region` 패키지, 공공데이터 적재 스크립트(`data/`)를 삭제했다.
- [Schema.sql](src/main/resources/Schema.sql)에는 `member`만 남겼다. `member.region_code`와 개편 전 테이블 정의를 삭제했다. 이미 만든 DB의 옛 테이블과 컬럼은 그대로 남으며 동작에는 영향이 없다.
- `REGION_NOT_FOUND` 오류 코드를 삭제했다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #24

- 새 DB에서 자유게시판 API가 500으로 실패하던 문제를 고쳤다. `Schema.sql`의 개편 전 `free_post`, `notice` 정의를 삭제해 [board.sql](src/main/resources/board.sql)의 정의로 만들어진다.

## 0.3.0-SNAPSHOT | 2026-12-22 | #22

- `Dockerfile`과 `docker-compose.yml`을 추가했다. `docker compose up --build -d`로 MySQL 8.4와 백엔드를 함께 띄운다. 값은 `.env`에서 읽는다([.env.example](.env.example)).

## 0.3.0-SNAPSHOT | 2026-12-22 | #20

- AI 길 추천 API `POST /api/ai/course-recommendations`를 추가했다. 그 시·도의 장소 추천 글을 후보로 SSAFY GMS(OpenAI `gpt-4.1-mini`)에 보내고, 후보에 없는 장소는 버린 뒤 이름과 좌표를 DB 값으로 채운다.
- 환경 변수 `GMS_KEY`, `GMS_MODEL`을 추가했다. 키가 없으면 503 `AI_UNAVAILABLE`을 돌려준다.

## 0.3.0-SNAPSHOT | 2026-12-21 | #15

- 자유게시판 목록(최신순)·본문·작성·수정·삭제 API를 추가했다. 목록은 시·도, 제목 검색, `mine`을 받는다.
- 공지사항 목록·내용 API는 전체 공개, 게시·수정·삭제는 운영자만 허용한다.
- `free_post`, `notice` 테이블을 [board.sql](src/main/resources/board.sql)로 추가했다.

## 0.3.0-SNAPSHOT | 2026-12-21 | #14

- 장소 추천 글 등록·목록·상세·수정·삭제와 좋아요 API를 추가했다. 목록은 시·도, 분류, 제목 검색, 정렬, `mine`을 받는다.
- `place_post`, `place_post_like` 테이블을 [place_post.sql](src/main/resources/place_post.sql)로 추가했다. 본문은 5000자까지 받는다.

## 0.3.0-SNAPSHOT | 2026-12-21 | #13

- 아이디 중복 확인, 회원가입, 로그인·로그아웃, 내 정보 조회·수정, 회원 탈퇴 API를 추가했다.
- 아이디는 영문 소문자·숫자·밑줄 4~30자, 비밀번호는 공백 없는 ASCII 8~64자(BCrypt 72바이트 제한), 닉네임은 1~30자다.
- 탈퇴하면 `status`를 `WITHDRAWN`으로 바꾸고 `withdrawn_at`을 기록한다. 탈퇴 회원의 아이디로는 다시 가입할 수 없다.

## 0.3.0-SNAPSHOT | 2026-12-21 | #12

- formLogin·httpBasic 대신 JWT(HS256) Bearer 토큰으로 인증한다. 세션과 CSRF 보호는 쓰지 않는다.
- 요청마다 토큰의 회원이 활동 상태인지 확인하고 `member.role`을 권한으로 쓴다.
- 실행 환경에 `JWT_SECRET`이 필요하다. 비밀번호 해시용 BCrypt `PasswordEncoder`를 추가했다.

## 0.3.0-SNAPSHOT | 2026-12-19 | #5

- [공공데이터 초기 적재](data/README.md)와 지역 목록, 네이버 좌표 변환, 공공 장소 검색을 추가했다.

## 0.2.0-SNAPSHOT | 2026-12-19 | #3

- 목록 API용 PageQuery와 PageResponse를 추가했다. 기본값은 1페이지, 20건이다.
- MVC 검증 오류, 도메인 예외, 인증·권한 오류에 동일한 JSON 응답 형식을 적용했다.
- 단건 응답은 DTO를 직접 반환하며 204 응답에는 본문을 추가하지 않는다.

## 0.1.0-SNAPSHOT | 2026-12-19 | #1

- MySQL 데이터소스와 MyBatis XML 매퍼를 연결하고 DB 컬럼의 밑줄 표기를 Java의 camelCase로 변환한다.
- ERD 기준 11개 테이블을 생성하는 [Schema.sql](src/main/resources/Schema.sql)을 추가했다.
- 테스트용 MySQL에서 한글 지역 데이터를 삽입하고 XML 매퍼로 읽은 뒤 트랜잭션을 롤백한다.
