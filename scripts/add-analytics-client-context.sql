-- analytics_log: 접속 IP·기기 구분 (관리자 백오피스 조회용)
-- ddl-auto=update 환경에서는 JPA가 컬럼을 추가합니다. 운영 DB 수동 반영 시 실행하세요.
ALTER TABLE analytics_log ADD COLUMN client_ip VARCHAR(45) NULL;
ALTER TABLE analytics_log ADD COLUMN device_type VARCHAR(20) NULL;
