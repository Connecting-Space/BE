USE booster_perf;

START TRANSACTION;

DELETE FROM analytics_log
WHERE event_id = 1
  AND booth_id = 1;

UPDATE booth
SET view_count = 0,
    visitors_count = 0,
    cooldown_view_count = 0,
    cooldown_view_count_backfilled = b'1'
WHERE id = 1;

UPDATE event
SET view_count = 0,
    visitors_count = 0,
    cooldown_view_count = 0,
    cooldown_view_count_backfilled = b'1'
WHERE id = 1;

COMMIT;

SELECT COUNT(*) AS total_logs FROM analytics_log;

SELECT id, view_count, visitors_count, cooldown_view_count
FROM booth WHERE id = 1;

SELECT id, view_count, visitors_count, cooldown_view_count
FROM event WHERE id = 1;