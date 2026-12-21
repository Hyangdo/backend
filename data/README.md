# 지역과 공공 장소 초기 적재

Schema.sql 적용 후 Node.js 22 이상과 MySQL 8.4 클라이언트로 backend에서 실행한다. DB 이름과 계정은 로컬 환경에 맞춘다.

```sh
node data/import.mjs > seed.sql
mysql -u hyangdo -p hyangdo < seed.sql
```

PowerShell에서는 두 번째 명령 대신 `Get-Content -Raw seed.sql | mysql.exe -u hyangdo -p hyangdo`를 사용한다. 재실행 시 지역 코드와 (source, source_ref) 기준으로 갱신한다. 기존 행은 삭제하지 않는다. 표준데이터는 이름이나 주소가 바뀌면 새 행으로 처리된다.

## 데이터 범위

- [행정안전부 주민등록 인구통계](https://jumin.mois.go.kr/statMonth.do) 2026년 11월 시군구별 총인구에서 광역 합계, 하위 구가 있는 시 합계, 출장소를 제외했다. regions.tsv 열은 코드, 시도, 시군구, 인구, 위도, 경도다.
- 지도 초기 위치는 [korea-sigungu-geocoding 1.3.1](https://www.npmjs.com/package/korea-sigungu-geocoding) 경계의 가장 많은 꼭짓점을 가진 외곽선 좌표 평균이다. 전남광주통합특별시는 기존 시군구 이름을 대조했다. 인천 제물포·영종·서해·검단구와 화성시 4개 구는 개편 전 경계에 없어 수동 근삿값을 썼다. 행정구역 판정에는 사용하지 않는다.
- [전국관광지정보표준데이터](https://www.data.go.kr/data/15021141/standard.do)와 [전국전통시장표준데이터](https://www.data.go.kr/data/15012894/standard.do)의 2026-12-19 공개 미리보기에서 주소와 좌표로 매칭한 일부 자료다. places.tsv 열은 지역 코드, 출처, 이름, 주소, 위도, 경도다. 전체 목록이나 사진은 포함되지 않는다.
- 한국관광공사 국문 관광정보 KorService2 JSON을 확보한 경우 `node data/import.mjs page1.json page2.json > seed.sql`로 적재한다. 법정동 시도·시군구 코드, contentid, 좌표가 필요하다. 음식점은 FOOD로 분류하고 firstimage 또는 firstimage2 URL을 저장한다. 표준데이터와 출처별 ID가 달라 같은 관광지가 겹칠 수 있다.

## 좌표 변환

서버 환경 변수 NAVER_MAP_CLIENT_ID, NAVER_MAP_CLIENT_SECRET에 Reverse Geocoding 사용 권한이 있는 키를 설정한다. 키가 없거나 변환에 실패하면 404 REGION_NOT_FOUND를 반환한다. 브라우저에는 지도 표시용 ID만 설정한다.
