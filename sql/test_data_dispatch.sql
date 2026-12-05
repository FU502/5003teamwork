-- 仓库三级树
INSERT INTO warehouse (id, name, parent_id, lat, lng) VALUES
(1, 'Regional-A', NULL, 22.30, 114.17),
(2, 'District-B', 1, 22.32, 114.19),
(3, 'District-C', 1, 22.35, 114.22),
(4, 'Station-D', 2, 22.28, 114.15),
(5, 'Station-E', 3, 22.33, 114.20);

-- rider
INSERT INTO rider (id, phone, position_id, available, current_lat, current_lng) VALUES
(101, '13800000001', 2, 1, 22.32, 114.19),
(102, '13800000002', 3, 1, 22.35, 114.22),
(103, '13800000003', 4, 1, 22.28, 114.15),
(104, '13800000004', 5, 0, 22.33, 114.20);

-- 物流单
INSERT INTO delivery_order
(id, user_id, business_type, status, origin_warehouse_id, current_warehouse_id,
 next_warehouse_id, dest_warehouse_id, pickup_lat, pickup_lng, created_at)
VALUES (1001, 1, 0, 'PENDING', 5, 5, 5, 2, 22.33, 114.20, NOW());

-- 跑腿单
INSERT INTO delivery_order
(id, user_id, business_type, status, pickup_lat, pickup_lng,
 dynamic_fee, verify_code, verify_used, errand_type, pickup_code, created_at)
VALUES (1002, 1, 1, 'PENDING', 22.31, 114.18, 12.50, '1234', 0, 'SEND', '放门口', NOW());
