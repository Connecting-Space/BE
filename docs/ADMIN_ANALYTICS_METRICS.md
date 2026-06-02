# 관리자 Analytics 백오피스 — 지표 정의서

데이터 엔지니어·분석가용 문서입니다. 화면(`/dashboard/admin-analytics`)에 표시되는 지표가 **어떤 원천 데이터에서, 어떤 규칙으로** 계산되는지 정리합니다.

---

## 1. 개요

| 항목 | 내용 |
|------|------|
| **원천 테이블** | `analytics_log` |
| **API** | `GET /api/admin/analytics/overview`, `GET /api/admin/analytics/hourly-trend`, `GET /api/admin/analytics/logs` |
| **구현** | `AdminAnalyticsServiceImpl`, `AnalyticsSessionAggregator`, `AdminAnalyticsOverviewSupport` |
| **권한** | 관리자(`ADMIN`)만 접근 |

상단 **필터**를 적용하면 overview·hourly-trend·원천 로그 **모두 동일 조건**으로 조회합니다.

---

## 2. 시간대·날짜 (필수)

### 2.1 DB 시각 해석

- `analytics_log.created_at`은 **`LocalDateTime` UTC 벽시계**로 저장됩니다.
- API JSON 직렬화 시 `Z`(UTC) offset이 붙습니다. (`ApiDateTimeFormat`)
- 프론트 원천 로그 표시는 **KST**로 변환합니다. (`formatDateTimeKst`)

### 2.2 집계 달력

- **모든 “N일” 구간·일별·주별 라벨·시간대별(0–23시) 버킷은 KST(Asia/Seoul) 기준**입니다.
- 구현: `AnalyticsDateTimeSupport` (`sinceKstDaysUtc`, `kstDate`, `kstHour`, `kstDayToUtcRange`)
- MySQL 일별 집계 SQL: `DATE(CONVERT_TZ(created_at, '+00:00', '+09:00'))`

### 2.3 구간 정의

| 표현 | 의미 (KST) |
|------|------------|
| **7일** | 오늘 포함 최근 7개 **KST 날짜** |
| **30일** | 오늘 포함 최근 30개 **KST 날짜** |
| **60일** | 조회 트렌드·증감용 로그 로딩 윈도우 (일부 KPI는 30일만 사용) |
| **4주** | KST 월요일 시작 주(week start) 기준 최근 4주 |

`since30` 예: KST 오늘이 5/29이면 `created_at >=` KST 4/30 00:00에 해당하는 UTC 시각.

---

## 3. 집계 방식 두 가지 (가장 중요)

대시보드 지표는 **반드시** 아래 둘 중 하나로 나뉩니다. 혼동 시 숫자가 맞지 않습니다.

### A. 조회 세션 (Session KPI)

**대상 action**

- `EVENT_VIEW`, `BOOTH_VIEW`, `BOARD_VIEW`

**파이프라인** (`AnalyticsSessionAggregator`)

1. **요청 버스트 제거** (`dedupeViewRequestBursts`)
   - 동일 `actor_key` + 동일 action + 동일 조회 대상
   - **15초 이내** 연속 로그 → 1건으로 축소
   - 조회 대상 키: `event:{eventId}`, `booth:{boothId}`, `board:{targetKey}`
2. **30분 방문 세션**
   - 버스트 제거 후, 동일 `actor_key` 기준
   - 이전 로그와 **30분 미만** 간격이면 같은 세션
   - **30분 이상** 벌어지면 새 세션 +1

**사용처**

- 조회 세션 (30일) KPI
- 일별/주별 **조회** 트렌드 (파란선)
- 이벤트/부스 **조회 TOP**
- 접속 기기 비중
- 시간대별 접속 추세 (선택일 0–23시)
- `eventViews30d` / `boothViews30d` / `boardViews30d` (action_type별 세션)
- 액션 유형별 상세 중 **조회 3종** 건수

### B. Raw 로그 건수 (Row Count)

**의미**: 필터 조건에 맞는 `analytics_log` **행 수** (`COUNT(id)`). 세션·버스트 제거 **없음**.

**사용처**

- 원천 로그 (30일) KPI
- 참여 (30일) KPI
- 일별/주별 **참여** 트렌드 (주황선)
- 부스 **참여 TOP**
- 로그 유형별 타일 중 좋아요·댓글·링크·부스 운영·회원 (개별 action raw)
- `uniqueActors30d` (아래는 DISTINCT이지만 세션 아님)

---

## 4. actor_key

| 패턴 | 의미 |
|------|------|
| `M:{memberId}` | 로그인 회원 |
| `V:{visitorUuid}` | 비로그인 방문자(쿠키 UUID) |

- **고유 actor (30일)**: 최근 30일 필터 내 `COUNT(DISTINCT actor_key)`
- 조회 세션과 무관하게 **로그 1행당 actor 1명**으로 distinct

---

## 5. 필터

| 파라미터 | 동작 |
|----------|------|
| `eventId` | 해당 이벤트 로그만 |
| `boothId` | 해당 부스 로그만 |
| `actionType` | 단일 action만 (조회 필터 시 참여 KPI 0 등) |
| `memberFilterId` | `member_id` 일치 |
| `memberName` / `memberEmail` | 회원 부분 일치 → ID 목록 (`member` 테이블 조회) |
| `visitorUuid` | 정확 일치 |
| `actorKey` | 정확 일치 |
| `clientIp` | `client_ip` 부분 일치 (대소문자 무시) |

회원 이름·이메일 검색 결과가 없으면 `member_id IN (-1)` 로 **0건** 처리됩니다.

---

## 6. 핵심 KPI 카드

| UI 라벨 | API 필드 | 집계 | 기간 | 비고 |
|---------|----------|------|------|------|
| 조회 세션 (30일) | `viewEvents30d` | **조회 세션** | 30일 | EVENT+BOOTH+BOARD_VIEW 합산 세션 |
| 고유 actor (30일) | `uniqueActors30d` | `COUNT(DISTINCT actor_key)` | 30일 | 세션 아님 |
| 참여 (30일) | `engagements30d` | **raw** | 30일 | 아래 참여 4 action 합 |
| 원천 로그 (30일) | `totalLogs30d` | **raw** | 30일 | action 종류 무관 전체 행 |
| 회원가입 (7일) | `memberSignups7d` | **raw** | 7일 | `MEMBER_SIGNUP` |
| 로그인 (7일) | `memberLogins7d` | **raw** | 7일 | `MEMBER_LOGIN` |

### 참여 (engagements)에 포함되는 action

```
BOOTH_LIKE, EVENT_LIKE, COMMENT, EXTERNAL_LINK_CLICK, SHARE
```

### 증감률 (%)

- **조회 7일/30일**: KST 일별 **조회 세션** 합 — 직전 동일 길이 구간 대비
- **참여 7일/30일**: KST 일별 **raw 참여** 합 — 직전 동일 길이 구간 대비
- 공식: `(현재 - 이전) / 이전 × 100`, 이전이 0이면 `null`

---

## 7. 로그 유형별 타일 (30일)

| UI 라벨 | API 필드 | action_type | 집계 |
|---------|----------|-------------|------|
| 이벤트 조회 | `eventViews30d` | `EVENT_VIEW` | 조회 세션 |
| 부스 조회 | `boothViews30d` | `BOOTH_VIEW` | 조회 세션 |
| 게시글 조회 | `boardViews30d` | `BOARD_VIEW` | 조회 세션 |
| 부스 좋아요 | `boothLikes30d` | `BOOTH_LIKE` | raw |
| 이벤트 좋아요 | `eventLikes30d` | `EVENT_LIKE` | raw |
| 댓글 | `comments30d` | `COMMENT` | raw |
| 외부 링크 | `externalLinkClicks30d` | `EXTERNAL_LINK_CLICK` | raw |
| 공유 | (액션 상세·참여 KPI에 포함) | `SHARE` | raw · `target_key` 예: `method:native`, `method:clipboard` |
| 부스 운영 | `boothOperations30d` | `BOOTH_CLAIM`, `BOOTH_CO_OWNER_ADDED`, `BOOTH_UPDATE`, `BOOTH_DELETE` | raw 합 |
| 가입 (7일) | `memberSignups7d` | `MEMBER_SIGNUP` | raw |
| 로그인 (7일) | `memberLogins7d` | `MEMBER_LOGIN` | raw |

---

## 8. 차트·패널별 정의

### 8.1 접속 기기 비중 (30일)

| 버킷 | `device_type` |
|------|----------------|
| 웹(PC) | `DESKTOP` |
| 모바일·태블릿 | `MOBILE`, `TABLET` |

- `UNKNOWN`·NULL 등 미분류 기기는 **집계·표시에서 제외** (웹 vs 모바일·태블릿 비중만 표시)
- 기준: 최근 30일 **조회 로그** (`viewLogs30`)
- 값: 버킷별 **조회 세션** 수 (%는 위 두 버킷 합계 대비, FE 계산)

### 8.2 시간대별 접속 추세

- API: `GET /api/admin/analytics/hourly-trend?date=YYYY-MM-DD`
- **선택한 KST 날짜** 하루, **0시–23시** (KST)
- **조회 세션** (버스트 제거 + 30분 세션)
- `actionType` 필터가 **비조회**이면 빈 차트(0)

### 8.3 활동 트렌드 (`BoothTrendAnalysisPanel`)

| 시리즈 | 색 | 데이터 | 집계 |
|--------|-----|--------|------|
| 조회 세션 | 파랑 | `dailyViewTrend` / `dailyViewTrend30` / `weeklyViewTrend` | 조회 세션 |
| 참여 | 주황 | `dailyEngagementTrend` / `dailyEngagementTrend30` / `weeklyEngagementTrend` | **raw** 참여 |

- 패널 내 “조회 세션 (30일)” / “고유 actor” KPI는 overview와 동일 필드 연결
- **4주** 탭: KST **월요일** 주 시작 기준 합산

### 8.4 로그 카테고리 구성 (파이, 30일)

`actionBreakdown`을 카테고리로 묶은 값 (`engagementMix`):

| 라벨 | 포함 |
|------|------|
| 조회 | 조회 3종 **세션 합** (`viewEvents30d`와 동일 개념) |
| 참여(좋아요·댓글·링크·공유) | 참여 5 action **raw** 합 |
| 부스 운영 | BOOTH_CLAIM, CO_OWNER_ADDED, UPDATE, DELETE raw |
| 회원 활동 | LOGIN, LOGOUT, SIGNUP raw |
| 레거시/기타 | SHARE, BOOTH_CLICK, IMAGE_CLICK 등 |

### 8.5 액션 유형별 상세 (가로 막대, 30일)

- `countByActionTypeForAdminFilters`로 action별 raw count 조회
- **조회 3종만** Java에서 `countSessionsForActionType`으로 **세션 수로 덮어씀**
- 그 외 action은 **raw 그대로**

### 8.6 TOP 랭킹

| 차트 | 정렬 기준 | 집계 | 비고 |
|------|-----------|------|------|
| 이벤트 조회 TOP | 조회 세션 내림차순 | **조회 세션** / event | `eventId` 필터 있으면 **미표시** |
| 부스 조회 TOP | 조회 세션 내림차순 | **조회 세션** / booth | |
| 부스 참여 TOP | raw count 내림차순 | **raw** / booth | 참여 4 action |

### 8.7 회원 활동 트렌드 (7일)

- `MEMBER_LOGIN`, `MEMBER_LOGOUT`, `MEMBER_SIGNUP` **raw** 일별 (KST)
- 최근 **7일**만

---

## 9. 원천 로그 테이블

- API: `GET /api/admin/analytics/logs`
- 필터와 동일 조건의 **`analytics_log` 행 그대로** (페이지네이션, 최신순)
- `totalLogs30d`와 **같은 필터**이면, 30일 윈도우 내 행 수는 KPI와 일치 (페이지 단위로만 잘림)

주요 컬럼: `action_type`, `actor_key`, `event_id`, `booth_id`, `client_ip`, `device_type`, `created_at`(API는 ISO UTC)

---

## 10. action_type 전체 목록

| action_type | 신규 수집 | 대시보드 분류 |
|-------------|-----------|----------------|
| `EVENT_VIEW` | O | 조회(세션) |
| `BOOTH_VIEW` | O | 조회(세션) |
| `BOARD_VIEW` | O | 조회(세션) |
| `BOOTH_LIKE` | O | 참여(raw) |
| `EVENT_LIKE` | O | 참여(raw) |
| `COMMENT` | O | 참여(raw) |
| `EXTERNAL_LINK_CLICK` | O | 참여(raw) |
| `SHARE` | O | 참여(raw) · 부스 모달 공유 버튼 |
| `BOOTH_CLAIM` | O | 부스 운영(raw) |
| `BOOTH_CO_OWNER_ADDED` | O | 부스 운영(raw) |
| `BOOTH_UPDATE` | O | 부스 운영(raw) |
| `BOOTH_DELETE` | O | 부스 운영(raw) |
| `MEMBER_LOGIN` | O | 회원(raw) |
| `MEMBER_LOGOUT` | O | 회원(raw) |
| `MEMBER_SIGNUP` | O | 회원(raw) |
| `BOOTH_CLICK`, `IMAGE_CLICK` | X (레거시) | 레거시/기타 |

---

## 11. 조회 세션 알고리즘 (요약 다이어그램)

```mermaid
flowchart LR
  A[analytics_log<br/>VIEW actions] --> B[15초 버스트 제거<br/>actor+action+target]
  B --> C[actor_key별 정렬]
  C --> D[30분 간격으로<br/>세션 카운트 +1]
  D --> E[KPI / 일별 / 시간대별]
```

---

## 12. 검증·대조 시 체크리스트

1. **원천 로그 (30일)** vs `SELECT COUNT(*) FROM analytics_log WHERE created_at >= ...`  
   → 필터·KST 30일 경계 동일해야 함 (UTC 변환 주의).

2. **조회 세션** vs raw `EVENT_VIEW` 건수  
   → 세션이 raw보다 **작거나 같음** (정상).

3. **고유 actor** vs 조회 세션  
   → 서로 다른 정의; 직접 비교 불가.

4. **참여 트렌드(주황)** vs **조회 트렌드(파랑)**  
   → 주황은 raw, 파랑은 세션 — 같은 날 숫자가 비슷해도 의미 다름.

5. **부스 참여 TOP** vs **부스 조회 TOP**  
   → 참여 TOP은 raw, 조회 TOP은 세션.

6. **시간대별 차트** vs 원천 로그 KST 시각  
   → 선택일·KST 시각대별로 VIEW 로그를 세션 규칙에 넣어 합산.

---

## 13. 코드 위치 빠른 참조

| 주제 | 파일 |
|------|------|
| Overview 집계 | `AdminAnalyticsServiceImpl#getOverview` |
| 시간대별 | `AdminAnalyticsServiceImpl#getHourlyTrendForDate` |
| 세션 로직 | `AnalyticsSessionAggregator` |
| Action 분류·기간 | `AdminAnalyticsOverviewSupport` |
| KST/UTC | `AnalyticsDateTimeSupport` |
| SQL 일별 | `AnalyticsLogRepository#countByDayForAdminFilters` |
| FE 대시보드 | `components/admin/admin-analytics-dashboard.tsx` |

---

## 14. 변경 이력

| 날짜 | 내용 |
|------|------|
| 2026-05-29 | KST 집계 통일, 시간대별(선택일) API, IP 필터, 기기 비중 문서화 |

문의·정의 변경 시 이 문서와 `AdminAnalyticsServiceImpl` 구현을 함께 업데이트해 주세요.
