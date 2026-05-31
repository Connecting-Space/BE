# Rate Limit 명세 (Connecting Space API)

> Notion 등에 그대로 붙여넣기용.  
> **적용 위치:** `api.connecting-space-back.cloud` → Nginx(1차) → Spring Docker(2차)  
> **저장:** Spring = EC2 메모리(in-memory). Redis 미사용.  
> **초과 응답:** HTTP `429`, Spring 코드 `USER4290` / 가입 `USER4291`

---

## 1. 레이어 역할

| 레이어 | 역할 | 비고 |
|--------|------|------|
| **Nginx** | IP·경로별 1차 차단 (DDoS, 스캔, 대량 POST) | EC2에서 직접 설정 |
| **Spring** | IP / 이메일 / 회원ID 기준 비즈니스 한도 | `app.rate-limit.*` 설정 |

---

## 2. Spring Rate Limit (구현 완료)

### 2-1. 인증 · 가입 · 계정

| API | 기준 | 한도 | 구현 위치 |
|-----|------|------|-----------|
| `POST /api/auth/login` | IP | 20 / 15분 | `AuthController` |
| | email | 10 / 15분 | |
| `POST /api/auth/refresh` | IP | 30 / 분 | `RateLimitFilter` |
| `POST /api/members/signup` | IP | **1 성공 / 일** (실패 시도 미집계) | `MemberServiceImpl` |
| `POST /api/auth/social/complete-signup` | IP | **1 성공 / 일** (동일 버킷) | `MemberServiceImpl` |
| `GET /api/members/check-email` | IP | 30 / 15분 | `RateLimitFilter` |
| `POST /api/members/email-verification/send` | IP | 10 / 시간 | `MemberServiceImpl` |
| | email | 3 / 시간 | |
| `POST /api/members/email-verification/verify` | IP | 20 / 시간 | `MemberServiceImpl` |
| | email | 10 / 시간 | |
| `POST /api/members/temp-password` | IP | 5 / 시간 | `MemberServiceImpl` |
| | email | 2 / 시간 | |

> 소셜 OAuth 진입(`/login/oauth2/**`)은 Spring rate limit 없음 → Nginx `auth` zone 권장.

### 2-2. Analytics · 초대

| API | 기준 | 한도 | 구현 위치 |
|-----|------|------|-----------|
| `POST /api/analytics/**` | IP | 120 / 분 | `RateLimitFilter` |
| `GET .../booth-*-invites/preview` | IP | 30 / 15분 | `RateLimitFilter` |
| `POST .../booth-*-invites/claim` | IP | 20 / 15분 | `RateLimitFilter` |

### 2-3. 쓰기 · 상호작용 (로그인 필요)

| API | 기준 | 한도 | 구현 위치 |
|-----|------|------|-----------|
| `POST /api/comments` | memberId | 10 / 분 | `RateLimitFilter` |
| `POST/DELETE /api/*-likes/*/like` | memberId | 60 / 분 | `RateLimitFilter` |
| `POST /api/events/{id}/participation-requests` | memberId + eventId | 3 / 일 | `RateLimitFilter` |
| `POST .../booth-claim-invites` (mint) | memberId | 20 / 일 | `RateLimitFilter` |
| `POST .../booth-slot-invites` (mint) | memberId | 20 / 일 (동일 버킷) | |
| `POST /api/booths/{id}/co-owner-invites` | memberId | 20 / 일 (동일 버킷) | |
| `POST /api/booths/inline-image/upload` | memberId | 30 / 시간 | `RateLimitFilter` |
| `POST /api/booths/create`, `.../precreate` | memberId | 15 / 10분 | `RateLimitFilter` |
| `POST /api/events/create`, `.../update` | memberId | 15 / 10분 | `RateLimitFilter` |
| `POST /api/booths/update/{id}` | memberId | 15 / 10분 | `RateLimitFilter` |

---

## 3. 설정 키 (환경변수)

| YAML | 환경변수 | 기본값 |
|------|----------|--------|
| `app.rate-limit.enabled` | `RATE_LIMIT_ENABLED` | `true` |
| `signup.ip-max-per-day` | `RATE_LIMIT_SIGNUP_IP_DAY` | `1` (IP당 **성공** 가입만 집계) |
| `login.ip-max-per-15-minutes` | `RATE_LIMIT_LOGIN_IP_15M` | `20` |
| `login.email-max-per-15-minutes` | `RATE_LIMIT_LOGIN_EMAIL_15M` | `10` |
| `analytics.ip-max-per-minute` | `RATE_LIMIT_ANALYTICS_IP_MIN` | `120` |

전체 목록: `src/main/resources/application.yml` → `app.rate-limit`

---

## 4. Nginx Rate Limit (EC2에서 직접 적용)

파일: `deploy/nginx-rate-limit.conf.example` 참고.

| Zone | 용도 | 권장 한도 |
|------|------|-----------|
| `global` | 전체 `/api/**` | 20 req/s, burst 40 |
| `auth` | login, signup, email, refresh | 10 req/min |
| `analytics` | `/api/analytics/` | 30 req/min |
| `invite` | preview, claim | 20 req/min |
| `write` | comment, like, upload, POST | 60 req/min |
| `conn` | 동시 연결 | IP당 40 |

**제외:** `OPTIONS`, `/login/oauth2/**`, `/oauth2/**` (완화 또는 별도 zone)

---

## 5. 배포 체크리스트

- [ ] Spring 이미지 ECR 배포 (`RATE_LIMIT_ENABLED=true` 확인)
- [ ] Nginx `limit_req_zone` + `location` 블록 적용 후 `nginx -t && reload`
- [ ] `X-Forwarded-For` / `X-Real-IP`가 Spring까지 전달되는지 확인 (IP 기준 limit 정확도)
- [ ] 429 응답 FE 처리 (토스트/재시도 안내)

---

## 6. 한계 · 추후

| 항목 | 현재 | 추후 |
|------|------|------|
| 다중 EC2 | 인스턴스별 카운터 분리 | Redis / shared store |
| OAuth 진입 | Nginx만 | 필요 시 Spring bucket 추가 |
| Admin API | global만 | memberId 기준 선택 적용 |

---

*최종 업데이트: 2026-05-29*
