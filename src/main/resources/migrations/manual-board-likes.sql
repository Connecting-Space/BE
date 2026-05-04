-- 게시글 좋아요 집계/토글용 스키마
ALTER TABLE board
  ADD COLUMN likesCount INT NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS board_like (
  id BIGINT NOT NULL AUTO_INCREMENT,
  board_id BIGINT NOT NULL,
  member_id BIGINT NOT NULL,
  created_at DATETIME(6) NULL,
  updated_at DATETIME(6) NULL,
  deleted_at DATETIME(6) NULL,
  PRIMARY KEY (id),
  CONSTRAINT uq_board_like UNIQUE (board_id, member_id),
  INDEX idx_board_like_board (board_id),
  CONSTRAINT fk_board_like_board FOREIGN KEY (board_id) REFERENCES board (id),
  CONSTRAINT fk_board_like_member FOREIGN KEY (member_id) REFERENCES member (id)
);
