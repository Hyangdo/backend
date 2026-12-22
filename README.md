# 향도 백엔드

JDK 25와 MySQL 8.4 기준이다. 프로젝트의 Gradle Wrapper를 사용한다.

## Docker로 실행

MySQL과 백엔드를 한 번에 띄운다. Docker와 Docker Compose만 있으면 된다.

1. `.env.example`을 `.env`로 복사하고 `DB_PASSWORD`, `DB_ROOT_PASSWORD`, `JWT_SECRET`을 채운다. AI 길 추천을 쓰려면 `GMS_KEY`도, 장소 추천 글에 대표 사진을 붙이려면 `TOUR_API_KEY`도 채운다. `.env`는 커밋하지 않는다.
2. `docker compose up --build -d`를 실행한다. DB가 준비되면 백엔드가 뜨고, 없는 테이블을 만든다.
3. 백엔드는 `http://localhost:8080`, MySQL은 `localhost:3306`(`DB_PORT`로 변경)이다. 프론트엔드 개발 서버는 `/api`를 `localhost:8080`으로 넘긴다.

코드를 바꾼 뒤에는 `docker compose up --build -d`로 다시 빌드한다. `docker compose down`은 데이터를 남기고, `docker compose down -v`는 DB 데이터까지 지운다. 로그는 `docker compose logs -f backend`로 본다.

### 예시 데이터

시연이나 개발용으로 예시 회원 6명, 17개 시·도의 장소 추천 글 42건, 길 7개, 좋아요, 후기, 자유게시판 글, 공지를 넣을 수 있다. 여러 번 실행해도 결과가 같다.

```sh
docker compose exec -T db sh -c 'mysql --default-character-set=utf8mb4 -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" hyangdo' < dev/seed.sql
```

예시 회원은 `gumi01`, `busan01`, `jeju01`, `seoul01`, `jeonju01`과 운영자 `admin01`이고 비밀번호는 모두 `pass1234!`다. 실제 서비스 DB에는 넣지 않는다.

## 로컬 DB 연결

1. MySQL에서 `CREATE DATABASE IF NOT EXISTS hyangdo CHARACTER SET utf8mb4;`를 실행한다.
2. 실행 환경에 `DB_USERNAME`과 `DB_PASSWORD`를 지정한다. 다른 주소나 DB를 사용할 때는 `DB_URL`도 지정한다. 기본 주소는 `jdbc:mysql://localhost:3306/hyangdo`이다.
   JWT 서명 키 `JWT_SECRET`(32바이트 이상의 임의 문자열)도 지정한다. 토큰 유효 시간은 `JWT_EXPIRY`로 바꾸며 기본값은 `2h`다.
   AI 길 추천을 쓰려면 SSAFY GMS 팀 키를 `GMS_KEY`로 지정한다. 모델은 `GMS_MODEL`(기본 `gpt-4.1-mini`)로 바꾼다. 키가 없으면 AI 길 추천만 503을 돌려준다. 키는 커밋하지 않는다.
   장소 추천 글의 대표 사진을 찾으려면 공공데이터포털에서 받은 한국관광공사 TourAPI(국문 관광정보 서비스) 인증키를 `TOUR_API_KEY`로 지정한다. 키가 없으면 사진 없이 저장한다.
3. 처음에는 테이블 생성 권한이 있는 계정으로 아래 명령을 실행한다.

```powershell
.\gradlew.bat bootRun --args="--spring.sql.init.mode=always"
```

이후에는 `.\gradlew.bat bootRun`으로 실행한다. 기본값은 `DB_INIT_MODE=never`다.
[Schema.sql](src/main/resources/Schema.sql)은 없는 테이블만 생성한다. 기존 테이블의 구조 변경은 별도 SQL로 적용한다.

## MyBatis

`io.github.hyangdo` 하위 인터페이스에 `@Mapper`를 붙이고 XML을 `src/main/resources/mapper/` 아래에 둔다.
XML의 namespace는 인터페이스의 전체 클래스명과 일치해야 한다. 예를 들어 `login_id`는 `loginId`에 매핑된다.

## API 응답 규칙

- 단건은 DTO를 직접 반환한다. 생성 시 HTTP 201을 사용하고, 본문이 없는 응답은 `ResponseEntity.noContent().build()`로 반환한다.
- 페이지 목록은 컨트롤러에서 `@Valid @ModelAttribute PageQuery query`로 받는다. 기본값은 `page=1`, `size=20`이며 둘 다 양수여야 한다. 조회 시 `query.offset()`과 `query.size()`를 사용하고 `PageResponse.of(items, query, totalCount)`를 반환한다.
- 도메인 오류는 예를 들어 `throw new ApiException(ErrorCode.LOGIN_ID_TAKEN);`으로 처리한다. 필드별 사유가 있으면 두 번째 인자로 `List<ApiError.FieldError>`를 전달한다. 사유에는 사용자 입력 원문이나 내부 예외 메시지를 넣지 않는다.
- 회원 전용 API는 `Authorization: Bearer {토큰}` 헤더로 인증한다. 세션을 쓰지 않으므로 CSRF 보호는 끈다. 공개 경로는 `ApiSecurityConfig`에 추가한다.
- 토큰은 `JwtTokens.issue(loginId)`로 발급한다. 요청마다 토큰의 회원이 `ACTIVE`인지 확인하고, 아니면 401을 반환한다. 권한은 `member.role`에 따라 `ROLE_USER` 또는 `ROLE_ADMIN`이다.

목록 응답 예시

```json
{"items": [], "page": 1, "size": 20, "totalCount": 0}
```

오류 응답 예시 (HTTP 400)

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력값을 확인해 주세요.",
  "fieldErrors": [{"field": "page", "reason": "페이지는 1 이상이어야 합니다."}]
}
```

## 테스트

일반 테스트는 `.\gradlew.bat test`로 실행한다. MySQL 통합 테스트는 별도 DB를 준비한 뒤 아래처럼 실행한다.
`DB_USERNAME`과 `DB_PASSWORD`에는 해당 테스트 DB의 테이블 생성 및 읽기·쓰기 권한이 있는 계정을 지정한다.

```powershell
$env:TEST_DB_URL = 'jdbc:mysql://localhost:3306/hyangdo_test'
.\gradlew.bat test
```

`TEST_DB_URL`을 생략하면 MySQL 통합 테스트는 건너뛴다. 테스트용 테이블은 유지되고 테스트에서 입력한 데이터는 롤백된다.

## 길 등록

`POST /api/courses`는 Spring Security의 `Principal.getName()`을 회원의 `login_id`로 사용한다. JWT의 subject가 `login_id`다. 요청 본문에서는 작성자 ID를 받지 않는다.

기존 개발 DB에는 회원 테이블을 만든 뒤 `src/main/resources/course.sql`을 한 번 적용한다. 새 DB에서는 `DB_INIT_MODE=always`로 초기화할 때 두 스키마가 차례로 적용된다. 기존 저장 길 테이블의 데이터는 이전하지 않는다.

## 장소 추천 글

기존 개발 DB에는 `src/main/resources/place_post.sql`을 한 번 적용한다. 새 DB는 `DB_INIT_MODE=always` 초기화 때 함께 생성된다.

## 자유게시판·공지사항

기존 개발 DB에는 `src/main/resources/board.sql`을 한 번 적용한다. 공지사항 게시·수정·삭제는 `ApiSecurityConfig`에서 `ADMIN` 역할만 허용하고, 그 외 회원은 403이다.

`./gradlew test --tests '*CourseCreationTest'`는 외부 DB 없이 H2의 MySQL 호환 모드에서 길 등록과 트랜잭션 롤백을 검증한다.
