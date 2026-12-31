# 부스터 QR 분석과 작품집 API

기존 Spring Boot 애플리케이션이 신규 `domain/qr`, `domain/booklet`, `domain/boothRating` 패키지를 자동으로 등록한다. 기존 컨트롤러와 서비스는 수정하지 않았다. 프론트 진입점은 `/host/tools`와 `/visit/{eventId}`다.

## 적용 범위

기존 스키마에 신규 테이블 5개를 추가한다. Hibernate DDL 자동 업데이트를 사용하지 않는 MySQL 8.0.16 이상 환경에서는 [신규 테이블 생성 SQL](../scripts/add-booster-insights.sql)을 검토해 적용한다. 이미 같은 이름의 실험용 테이블이 있다면 컬럼과 제약을 먼저 대조한다. `IF NOT EXISTS`는 부분 적용된 테이블을 갱신하지 않는다.

| 테이블 | 역할 |
|---|---|
| `qr_placement` | 행사와 발급 코드, 설치 위치 핀, 현장·책자용 부스 ID |
| `qr_visit` | QR을 연 시각, 행사별 가명 식별값, 기한이 있는 방문 토큰 |
| `qr_action` | 방문 이후의 상세 조회·외부 링크·공유·별점 |
| `booth_rating` | 회원별 부스당 1회, 1~5점과 선택 코멘트 |
| `event_booklet` | 행사별 작품집 편집 초안 |

서버의 기존 `VisitorIdService`를 사용한다. 운영 환경에서는 `APP_VISITOR_SECRET`에 비공개 고정 값을 설정한다. 원본 방문자 쿠키, IP, GPS, 평가 본문은 QR 분석 테이블에 복제하지 않는다. 기존 쿠키가 SameSite=Lax이므로 같은 사이트 내 프론트와 API 조합을 권장한다. 브라우저의 첫 응답에서 발급된 쿠키가 요청으로 돌아와야 서명 확인이 가능하다.

## API 요약

주최자·관리자 전용 경로는 `/api/dashboard/events/{eventId}` 아래에 있다. 서버에서 행사 단위 권한을 검증한다.

| 메서드와 상대 경로 | 기능 |
|---|---|
| `POST /qr`, `GET /qr` | 위치 QR 발급, 기간별 QR 목록 |
| `GET /qr/report?from=YYYY-MM-DD&to=YYYY-MM-DD` | 출처와 QR별 통계, 부스별 경로와 시간대별 이동 |
| `PATCH /qr/{code}/position`, `DELETE /qr/{code}/position` | 서버 지도용 설치 위치 핀 저장·해제 |
| `POST /qr/booths`, `POST /qr/booths/{boothId}` | 현장 부스 QR 일괄·개별 발급 |
| `POST /qr/booklet` | 수록 부스의 별도 책자 QR 발급 |
| `GET /booklet`, `POST /booklet` | 작품집 정보 조회와 초안 저장 |

관람객 요청은 공개·삭제 여부와 행사 소속을 확인한다. 쿠키 기반 쓰기 요청은 `GET /api/auth/csrf`에서 받은 헤더 이름과 토큰을 해당 쿠키와 함께 보낸다.

- `POST /api/analytics/events/{eventId}/qr/{code}`로 접속을 기록한다. 반환된 `boothId`가 있으면 해당 부스를 연다. 방문자를 구분할 수 없는 접속은 순방문·행동·경로에서 제외한다.
- `POST /api/analytics/events/{eventId}/qr/actions`는 토큰과 서명된 쿠키를 검증한다. 클라이언트는 상세 조회, 외부 링크 클릭, 공유만 전송할 수 있다. 링크·공유 귀속에는 해당 부스의 선행 조회가 필요하다.
- `GET /api/booths/{boothId}/ratings`로 평가를 읽고, 로그인 후 `POST /api/booth-ratings/{boothId}`에 `eventId`, `score`, 선택적인 `comment`와 `visitToken`을 보낸다. 서버가 실제 저장한 평가만 QR 행동과 연결한다. 분석 기록이 실패해도 평가 저장 결과는 유지한다. 심사위원 점수, 기존 좋아요·댓글 서비스, 기존 조회수 집계는 변경하지 않는다.

조회 기간은 한국 시간 기준 1~366일이다. QR을 연 후 30분 미만까지 후속 행동을 연결한다. 현장 동선은 현장 부스 QR만 사용하며 연속 중복을 합치고 30분 이상 간격에서 새 경로를 시작한다. 순방문은 브라우저 기준이며 출처별 합계가 행사 전체 고유 인원과 같을 필요는 없다.

## 검증

Java 21 환경에서 `./gradlew test --tests '*Qr*Test' --tests '*BookletServiceTest'`로 전용 테스트를 실행한다. 신규 테스트는 H2를 사용한다. 실제 배포 전에는 기존 로그인 쿠키가 새 요청으로 돌아오는지, 인쇄용 공개 주소가 올바른지, 배포 대상에 5개 테이블이 존재하는지 확인한다.
