-- 게시글 댓글 허용 여부(이벤트 공지). 기존 DB에 한 번만 적용.
ALTER TABLE board ADD COLUMN comments_enabled TINYINT(1) NOT NULL DEFAULT 1
COMMENT '이벤트 공지: 댓글 허용. 그 외 스코프는 true 유지';
