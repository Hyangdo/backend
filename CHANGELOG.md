# 백엔드 변경 이력

## 0.1.0-SNAPSHOT | 2026-12-19 | #1

- MySQL 데이터소스와 MyBatis XML 매퍼를 연결하고 DB 컬럼의 밑줄 표기를 Java의 camelCase로 변환한다.
- ERD 기준 11개 테이블을 생성하는 [Schema.sql](src/main/resources/Schema.sql)을 추가했다.
- 테스트용 MySQL에서 한글 지역 데이터를 삽입하고 XML 매퍼로 읽은 뒤 트랜잭션을 롤백한다.
