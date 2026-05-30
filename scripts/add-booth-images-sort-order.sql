-- booth_images 컬렉션 순서 보존 (대표=titleImage 먼저, JPA @OrderColumn)
-- MySQL 8+. 실행 전 백업 권장.

ALTER TABLE booth_images
    ADD COLUMN image_sort_order INT NULL;

UPDATE booth_images bi
INNER JOIN (
    SELECT bi2.booth_id,
           bi2.image_url,
           ROW_NUMBER() OVER (
               PARTITION BY bi2.booth_id
               ORDER BY
                   CASE
                       WHEN b.titleImage IS NOT NULL AND TRIM(b.titleImage) = TRIM(bi2.image_url) THEN 0
                       ELSE 1
                   END,
                   bi2.image_url
           ) - 1 AS sort_ord
    FROM booth_images bi2
    INNER JOIN booth b ON b.id = bi2.booth_id
) ranked ON bi.booth_id = ranked.booth_id AND bi.image_url = ranked.image_url
SET bi.image_sort_order = ranked.sort_ord;

ALTER TABLE booth_images
    MODIFY COLUMN image_sort_order INT NOT NULL;
