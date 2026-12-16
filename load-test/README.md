# Booster Analytics 성능 개선

## 1. 개선 배경

Booster는 행사 방문자의 부스 조회 및 행동 데이터를
수집하여 운영자에게 통계 정보를 제공하는 서비스다.

행사 특성상 특정 시간대에 방문 요청이 집중될 수 있어,
Analytics API의 부하 테스트를 진행하고 병목을 분석했다.

## 2. 테스트 환경

- MacBook Pro M3 Pro
- Java 21 / Spring Boot / Spring Data JPA
- Docker / MySQL 8.0
- k6: 부하 테스트
- JFR: JVM 스레드 및 락 경합 분석
- MySQL Performance Schema: SQL 실행 통계 분석
- Batch Size: 100
- Batch Collection Timeout: 1000ms
- Queue Capacity: 10000

모든 성능 측정은 로컬 테스트 환경에서 수행했다.

## 3. HTTP 요청 처리 병목 개선

### 문제 발견

200 RPS 부하 테스트에서 일부 요청의 응답 시간이
1초 이상 증가하고, k6에서 미실행 iteration이 발생했다.

JFR의 JavaMonitorEnter 이벤트를 분석한 결과,
HTTP 요청 스레드가 synchronized flush()에 진입하면서
락을 기다리는 상황을 확인했다.

### 원인

기존 구조에서는 HTTP 요청 스레드가 Queue에 데이터를
적재하는 것뿐만 아니라 DB 배치 작업도 수행할 수 있었다.

DB 작업 동안 모니터 락을 보유하기 때문에
다른 요청 스레드가 대기하는 문제가 발생했다.

### 개선 전

```mermaid
flowchart TD
    A[HTTP 요청 스레드] --> B[ConcurrentLinkedQueue]
    B --> C{배치 크기 도달}
    C -->|Yes| D[synchronized flush]
    C -->|No| F[HTTP 응답]
    S[Scheduler] --> D
    D --> E[MySQL 저장 및 집계]
    E --> F
```

### 개선 후

```mermaid
flowchart TD
    A[HTTP 요청 스레드] --> B[Bounded LinkedBlockingQueue]
    B --> C[HTTP 응답]
    B --> D[전용 Batch Worker]
    D --> E[로그 저장 및 집계]
    E --> F[MySQL Commit]
```

HTTP 요청 스레드는 Queue에 데이터를 적재하고 응답하며,
DB 작업은 전용 Worker가 순차적으로 처리하도록 변경했다.

이를 통해 배치 처리의 직렬성을 유지하면서
HTTP 요청 처리 경로에서 DB 작업을 분리했다.

### 검증 결과

200 RPS / 60초, 개선 전후 각각 2회 측정.

| 항목 | 개선 전 1차 | 개선 전 2차 | 개선 후 1차 | 개선 후 2차 |
|---|---:|---:|---:|---:|
| 평균 응답 시간 | 18.92ms | 27.50ms | 0.966ms | 0.809ms |
| p99 | 786.64ms | 1140ms | 5.15ms | 3.64ms |
| Dropped iterations | 58 | 71 | 0 | 0 |
| 완료 iterations | 11943 | 11930 | 12001 | 12001 |

별도의 JFR 진단에서 AnalyticsTrackBufferService의
모니터 락 이벤트는 개선 전 344건, 개선 후 0건으로 관측됐다.

이는 해당 클래스에서 관측된 이벤트의 비교이며,
시스템 전체의 락이 제거됐다는 의미는 아니다.

## 4. DB 접근 최적화

### 문제

Worker 분리 이후 MySQL 실행 통계를 분석한 결과,
개별 로그마다 조회수 UPDATE와 세션 SELECT가 반복됐다.

### 해결

- Java Map을 이용한 대상별 조회수 증가량 합산
- 신규 세션 증가량의 배치 단위 UPDATE
- IN절을 활용한 방문 기록 일괄 SELECT
- 로그 저장과 카운터 갱신의 트랜잭션 처리

### SQL 실행 횟수 비교

750 RPS / 60초 테스트에서 Worker 분리 직후와
최종 개선 버전의 핵심 SQL 실행 횟수를 비교했다.

| SQL | Worker 분리 직후 | 최종 버전 |
|---|---:|---:|
| INSERT | 45000 | 45001 |
| SELECT | 90000 | 902 |
| UPDATE | 180000 | 1353 |
| 합계 | 315000 | 47256 |

핵심 SQL 누적 실행 시간: 17.095초 → 5.157초

COMMIT, autocommit, 모니터링 쿼리는
핵심 SQL 집계 대상에서 제외했다.

누적 SQL 실행 시간은 전체 API 응답 시간이나
실제 배치 처리 완료 시간과는 다른 지표다.

## 5. 데이터 정합성 검증

성능 개선 과정에서 동일 방문자의 반복 조회가
신규 세션으로 정상 집계되지 않는 문제를 발견했다.

### 수정 사항

- 동일 방문자의 반복 요청 중복 제거
- 서로 다른 방문자의 독립적인 세션 집계
- 배치 전후 세션 수 비교를 통한 증가량 계산
- 15초 중복 제거 및 30분 세션 경계 검증

### 동일 방문자 반복 조회

| 항목 | 수정 전 | 수정 후 |
|---|---:|---:|
| 저장 로그 | 501 | 501 |
| 고유 방문자 | 1 | 1 |
| 일반 부스 조회수 | 501 | 501 |
| 부스 세션 | 0 | 1 |
| 이벤트 세션 | 0 | 1 |

최종 브랜치의 AnalyticsSessionRegressionTest
9개 테스트가 모두 통과했다.

## 6. 최종 부하 테스트

- 목표 요청률: 750 RPS
- 요청 발생 시간: 60초
- 완료 요청: 45001건
- 실제 요청률: 약 749.75 RPS
- HTTP 실패: 0건
- Dropped iterations: 0건
- p99 응답 시간: 3.54ms

테스트 종료 후 DB 확인 결과:

| 항목 | 결과 |
|---|---:|
| 저장 로그 | 45001 |
| 고유 actor | 45001 |
| 부스 조회수 | 45001 |
| 부스 visitors_count | 45001 |
| 부스 세션 | 45001 |
| 이벤트 세션 | 45001 |

각 요청에 서로 다른 actor를 사용한 테스트이며,
테스트 종료 후 최종 DB 반영 결과를 확인했다.

정확한 잔여 Queue 처리 시간은 측정하지 않았다.

## 7. 한계 및 향후 개선 방향

- 메모리 Queue는 비정상 종료 시 데이터 유실 가능성이 있다.
- HTTP 성공 응답은 DB 저장 완료가 아닌 Queue 적재 성공이다.
- DB 장애 및 Queue 포화 상황의 추가 검증이 필요하다.
- 단일 Worker는 서버 간 동시성까지 제어하지 않는다.
- 동일 방문자의 기록이 누적될수록 세션 조회 비용이 증가한다.
- Hibernate IDENTITY 전략에 따른 개별 INSERT가 남아 있다.
- 배치 크기 100은 테스트 설정값이며 최적값으로 검증하지 않았다.
- 운영 환경의 최대 처리량을 측정한 결과는 아니다.
- 측정 당시 JWT 필터의 별도 로컬 변경 사항이 존재하여
  모든 수치를 해당 성능 개선 커밋만의 효과로 단정하지 않는다.

증분 집계 알고리즘은 별도 브랜치에서 실험했으며,
실제 서비스에는 적용하지 않았다.

## 8. 관련 커밋

| 커밋 | 내용 |
|---|---|
| 29f5dde | 전용 Batch Worker 도입 |
| f9e2ed7 | 일반 조회수 UPDATE 통합 |
| a3b6806 | 세션 카운트 UPDATE 통합 |
| 0b428db | IN절 기반 세션 조회 최적화 |
| 5a47c9e | 방문 세션 집계 정합성 개선 |

최종 성능 개선 코드: perf/analytics-load-test

증분 집계 실험 코드:
perf/session-incremental-experiment (cbd8c65)

## 9. 로컬 측정 근거 파일

- baseline-200rps.txt
- baseline-200rps-repeat.txt
- diagnostic-200rps-locks.txt
- phase1-200rps.txt
- phase1-200rps-repeat.txt
- phase1-diagnostic-200rps-locks.txt
- phase1-750rps-sql.txt
- session-fix-750rps.txt
- session-fix-750rps-sql.txt
- session-fix-750rps-drain.txt
- session-repeated-before-db.txt
- session-repeated-after-db.txt

원본 측정 자료는 로컬 load-test/results에 보관한다.

## 10. 부하 테스트 실행 방법

### 사전 조건

- Java 21
- Docker 및 MySQL 8.0, MongoDB 7
- k6
- 로컬 Spring Boot 서버 (127.0.0.1:8080)
- 테스트 전용 DB: booster_perf
- 테스트용 이벤트 및 부스 ID: 1
- 테스트 환경에서 Rate Limit 비활성화
- Batch Size: 100
- Batch Collection Timeout: 1000ms
- Queue Capacity: 10000

테스트용 이벤트, 부스, 회원 데이터는 사전에 생성해야 한다.
현재 스크립트의 테스트 대상은 로컬 서버로 고정되어 있다.

### 일반 방문자 부하 테스트

```bash
k6 run -e RATE=750 -e DURATION=60s load-test/analytics-track.js
```

각 요청에서 서로 다른 방문자 UUID를 사용한다.

### 동일 방문자 반복 조회 테스트

```bash
k6 run -e RATE=200 -e DURATION=60s load-test/analytics-track-repeated.js
```

동일한 방문자의 반복 조회에 대한 세션 집계 정합성을 검증한다.

### 회귀 테스트

```bash
./gradlew test --tests "*AnalyticsSessionRegressionTest"
```

### 데이터 초기화 주의사항

reset.sql은 로컬 테스트 전용 DB의 로그를 삭제하고
조회수 및 세션 카운터를 초기화하는 스크립트다.

이전 배치 처리가 모두 완료된 이후에만 실행해야 하며,
운영 DB에서는 절대 실행하지 않는다.

현재 k6 스크립트는 최종 테스트 버전이며,
초기 측정 당시와 VU 설정 등 일부 조건이 다를 수 있다.

## 11. 측정 근거

주요 측정 결과를 evidence/summary.txt에 별도로 보관한다.
HTTP 응답 시간은 DB 저장 완료 시간을 의미하지 않는다.
전체 HTTP 통계에는 CSRF 발급 요청도 포함된다.
