-- 1. 多表联查：订单 + rider + 仓库 + 跑腿字段
SELECT o.id, o.business_type, o.status, o.dynamic_fee,
       r.phone AS rider_phone,
       w_origin.name AS origin_wh, w_dest.name AS dest_wh,
       o.errand_type, o.pickup_code
FROM delivery_order o
LEFT JOIN rider r ON o.rider_id = r.id
LEFT JOIN warehouse w_origin ON o.origin_warehouse_id = w_origin.id
LEFT JOIN warehouse w_dest   ON o.dest_warehouse_id = w_dest.id
WHERE o.created_at >= DATE_SUB(NOW(), INTERVAL 7 DAY)
ORDER BY o.created_at DESC LIMIT 100;

-- 2. 各仓库物流单量、平均派单距离、平均完成时长
SELECT o.origin_warehouse_id AS warehouse_id, COUNT(*) AS order_cnt,
       AVG(d.distance_km) AS avg_dispatch_distance,
       AVG(TIMESTAMPDIFF(MINUTE, o.created_at, o.completed_at)) AS avg_finish_min
FROM delivery_order o
LEFT JOIN dispatch_record d ON d.order_id = o.id AND d.success = 1
WHERE o.business_type = 0 AND o.status = 'DELIVERED'
GROUP BY o.origin_warehouse_id ORDER BY order_cnt DESC;

-- 3. 递归 CTE 拓扑路径（MySQL 8+）
WITH RECURSIVE path AS (
    SELECT id AS start_id, id AS current_id, CAST(id AS CHAR(1000)) AS route, 0 AS hops
    FROM warehouse WHERE id = 1
    UNION ALL
    SELECT p.start_id, w.id, CONCAT(p.route, '->', w.id), p.hops + 1
    FROM path p
    JOIN warehouse w ON w.parent_id = p.current_id OR p.current_id = w.parent_id
    WHERE p.hops < 10
)
SELECT route, hops FROM path WHERE current_id = 5 ORDER BY hops ASC LIMIT 1;

-- 4. 跑腿统计：按类型统计单量、平均费用、核销率
SELECT o.errand_type, COUNT(*) AS cnt, AVG(o.dynamic_fee) AS avg_fee,
       SUM(CASE WHEN o.verify_used = 1 THEN 1 ELSE 0 END) / COUNT(*) AS verify_rate
FROM delivery_order o WHERE o.business_type = 1 GROUP BY o.errand_type;

-- 5. rider 负载 Top 10
SELECT r.id, r.phone, COUNT(o.id) AS active_cnt
FROM rider r
LEFT JOIN delivery_order o ON o.rider_id = r.id
  AND o.status IN ('ASSIGNED','ACCEPTED','PICKED_UP','DELIVERING')
GROUP BY r.id, r.phone ORDER BY active_cnt DESC LIMIT 10;
