-- 기존 회원 Gmail 별칭 중복 방지 키 백필 (운영 1회, 충돌 시 수동 확인)
-- signup_dedup_key 컬럼은 JPA ddl-auto=update 로 생성된 뒤 실행

-- UPDATE member SET signup_dedup_key = ... 는 앱 로직(SignupDedupKeyUtil)과 동일 규칙으로
-- 배치 잡 또는 관리 스크립트로 채우는 것을 권장합니다.
