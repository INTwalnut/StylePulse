-- 已有生产任务占用其他排期，保留第 7 天完整产能供返单演示。
INSERT INTO t_capacity_hold (hold_id, slot_key, qty, status)
SELECT CONCAT('seed-',biz_date), CONCAT('1:1:',biz_date),
       CASE id WHEN 1 THEN 620 WHEN 2 THEN 440 WHEN 4 THEN 550 ELSE 430 END,
       'CONFIRMED'
FROM t_capacity_slot WHERE id IN (1,2,4,5);

INSERT INTO t_capacity_hold (hold_id, slot_key, qty, status, expire_at)
SELECT CONCAT('pending-',biz_date), CONCAT('1:1:',biz_date), 480, 'RESERVED',
       DATEADD('MINUTE', 30, CURRENT_TIMESTAMP)
FROM t_capacity_slot WHERE id=6;
