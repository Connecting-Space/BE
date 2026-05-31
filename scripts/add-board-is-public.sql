-- 게시글 비공개(is_public) 컬럼 — JPA ddl-auto=update 로 생성된 뒤 기존 행 백필용
UPDATE board SET is_public = TRUE WHERE is_public IS NULL;
