-- MySQL 8.0.16+ for an installation of the original schema with Hibernate DDL disabled.
-- Adds five new tables only. Run once before serving requests. IF NOT EXISTS does
-- not migrate tables from a previous experiment with different column definitions.
CREATE TABLE IF NOT EXISTS qr_placement (
    code VARCHAR(36) PRIMARY KEY,
    event_id BIGINT NOT NULL,
    label VARCHAR(60) NOT NULL,
    map_x DOUBLE NULL,
    map_y DOUBLE NULL,
    booth_id BIGINT NULL COMMENT 'On-site booth code only',
    booklet_booth_id BIGINT NULL COMMENT 'Booklet code only',
    UNIQUE KEY uq_qr_event_label (event_id, label),
    UNIQUE KEY uq_qr_event_booth (event_id, booth_id),
    UNIQUE KEY uq_qr_event_booklet (event_id, booklet_booth_id),
    CONSTRAINT ck_qr_one_destination CHECK (booth_id IS NULL OR booklet_booth_id IS NULL),
    CONSTRAINT fk_qr_event FOREIGN KEY (event_id) REFERENCES `event`(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS qr_visit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    placement_code VARCHAR(36) NOT NULL,
    visited_at DATETIME(6) NOT NULL COMMENT 'UTC',
    visitor_key VARCHAR(43) CHARACTER SET ascii COLLATE ascii_bin NULL,
    visit_token VARCHAR(36) NULL,
    UNIQUE KEY uq_qr_visit_token (visit_token),
    INDEX idx_qr_visited (placement_code, visited_at),
    CONSTRAINT fk_qr_placement FOREIGN KEY (placement_code) REFERENCES qr_placement(code) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS qr_action (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    visit_id BIGINT NOT NULL,
    booth_id BIGINT NOT NULL,
    action_type ENUM('BOOTH_VIEW','EXTERNAL_LINK_CLICK','SHARE','BOOTH_LIKE','COMMENT','RATING') NOT NULL,
    acted_at DATETIME(6) NOT NULL COMMENT 'UTC',
    source_id BIGINT NULL,
    UNIQUE KEY uq_qr_action_source (action_type, source_id),
    INDEX idx_qr_visit_booth_type (visit_id, booth_id, action_type),
    CONSTRAINT fk_qr_action_visit FOREIGN KEY (visit_id) REFERENCES qr_visit(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS booth_rating (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booth_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    score INT NOT NULL,
    review_text VARCHAR(1000),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    deleted_at DATETIME(6),
    CONSTRAINT uq_booth_rating_member UNIQUE (booth_id, member_id),
    CONSTRAINT chk_booth_rating_score CHECK (score BETWEEN 1 AND 5),
    INDEX idx_booth_rating_created (booth_id, created_at, id),
    CONSTRAINT fk_rating_booth FOREIGN KEY (booth_id) REFERENCES booth(id) ON DELETE CASCADE,
    CONSTRAINT fk_rating_member FOREIGN KEY (member_id) REFERENCES `member`(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS event_booklet (
    event_id BIGINT PRIMARY KEY,
    draft_json LONGTEXT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    deleted_at DATETIME(6),
    CONSTRAINT fk_event_booklet_event FOREIGN KEY (event_id) REFERENCES `event`(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
