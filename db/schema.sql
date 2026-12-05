-- =====================================================================
-- SDSC5003 Group Project - Intelligent Logistics Dispatch Platform
-- Merged schema: main (Courier subsystem) + member1/database-auth additions
--
-- Target: MySQL 8.x / MariaDB 10.4+
-- Usage:  mysql -u root test < db/schema.sql
--
-- Notes / deviations from member1's original schema:
--   1. status columns widened to VARCHAR(32) because the courier state
--      machine uses 'WAITING_DELIVERY_COURIER' (22 chars).
--   2. delivery_order.rider_id has NO foreign key: the Java code uses -1
--      as the "unassigned" sentinel, which would violate an FK.
--   3. Added courier / courier_task tables required by CourierService.
--   4. Added the 8 end-delivery columns required by DeliveryOrder.
-- =====================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS courier_task;
DROP TABLE IF EXISTS courier;
DROP TABLE IF EXISTS errand_order_detail;
DROP TABLE IF EXISTS order_status_log;
DROP TABLE IF EXISTS dispatch_record;
DROP TABLE IF EXISTS delivery_order;
DROP TABLE IF EXISTS rider;
DROP TABLE IF EXISTS app_user;
DROP TABLE IF EXISTS warehouse;

SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------------------
-- 1. Warehouse / station topology (level 1 = hub, 2..3 = downstream)
-- ---------------------------------------------------------------------
CREATE TABLE warehouse (
    id        BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name      VARCHAR(225) NOT NULL,
    longitude DECIMAL(10,7),
    latitude  DECIMAL(10,7),
    level     INT          NOT NULL,
    parent_id BIGINT,
    CONSTRAINT uk_warehouse_name UNIQUE (name),
    CONSTRAINT fk_warehouse_parent FOREIGN KEY (parent_id) REFERENCES warehouse (id),
    CONSTRAINT ck_warehouse_level CHECK (level BETWEEN 1 AND 3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- 2. End customer
-- ---------------------------------------------------------------------
CREATE TABLE app_user (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    phone      VARCHAR(20)  NOT NULL,
    nickname   VARCHAR(50),
    password   VARCHAR(100) NOT NULL COMMENT 'BCrypt hash',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_app_user_phone UNIQUE (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- 3. Trunk rider (station -> station relay)
-- ---------------------------------------------------------------------
CREATE TABLE rider (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    phone       VARCHAR(20)  NOT NULL,
    name        VARCHAR(50),
    password    VARCHAR(100) NOT NULL COMMENT 'BCrypt hash',
    status      VARCHAR(32)  NOT NULL DEFAULT 'free',
    rating      DECIMAL(3,2) NOT NULL DEFAULT 3.00,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    position_id BIGINT       NOT NULL,
    CONSTRAINT uk_rider_phone UNIQUE (phone),
    CONSTRAINT fk_rider_position FOREIGN KEY (position_id) REFERENCES warehouse (id),
    CONSTRAINT ck_rider_rating CHECK (rating BETWEEN 0 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- 4. Delivery order (logistics + errand share one table)
-- ---------------------------------------------------------------------
CREATE TABLE delivery_order (
    id                     BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id                BIGINT       NOT NULL,
    business_type          VARCHAR(20)  NOT NULL COMMENT '0 = logistics, 1 = errand',
    -- station names resolved from coordinates
    pickup_address         VARCHAR(255) NOT NULL,
    delivery_address       VARCHAR(255) NOT NULL,
    -- real door address + coordinates (end delivery)
    pickup_real_address    VARCHAR(255),
    pickup_longitude       DECIMAL(10,7),
    pickup_latitude        DECIMAL(10,7),
    delivery_real_address  VARCHAR(255),
    delivery_longitude     DECIMAL(10,7),
    delivery_latitude      DECIMAL(10,7),
    pickup_warehouse_id    BIGINT,
    delivery_warehouse_id  BIGINT,
    item_desc              VARCHAR(255),
    weight_kg              DECIMAL(8,2),
    -- WAITING_PICKUP_COURIER / PICKING_UP / PENDING / ACCEPTED /
    -- WAITING_DELIVERY_COURIER / DELIVERING / DELIVERED / CANCELLED
    status                 VARCHAR(32)  NOT NULL DEFAULT 'PENDING',
    rider_id               BIGINT COMMENT '-1 = unassigned (sentinel, no FK)',
    expected_fee           DECIMAL(10,2),
    created_at             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    route                  VARCHAR(1000),
    nf_route               VARCHAR(1000),
    current_position       BIGINT,
    next_position          BIGINT,
    KEY idx_order_status (status),
    KEY idx_order_available (status, current_position, next_position),
    KEY idx_order_pickup_station (status, pickup_warehouse_id),
    KEY idx_order_delivery_station (status, delivery_warehouse_id),
    KEY idx_order_user (user_id, created_at),
    CONSTRAINT fk_order_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT fk_order_pickup_wh FOREIGN KEY (pickup_warehouse_id) REFERENCES warehouse (id),
    CONSTRAINT fk_order_delivery_wh FOREIGN KEY (delivery_warehouse_id) REFERENCES warehouse (id),
    CONSTRAINT ck_order_type CHECK (business_type IN ('LOGISTICS', 'ERRAND', '0', '1'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- 5. Trunk dispatch record (one trip may bundle several orders)
-- ---------------------------------------------------------------------
CREATE TABLE dispatch_record (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    rider_id       BIGINT       NOT NULL,
    orders         VARCHAR(1000) NOT NULL COMMENT 'Legacy CSV consumed by batch dispatch',
    start_position BIGINT       NOT NULL,
    end_position   BIGINT       NOT NULL,
    status         VARCHAR(32)  NOT NULL,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finish_time    DATETIME,
    KEY idx_dispatch_rider (rider_id, status),
    CONSTRAINT fk_dispatch_rider FOREIGN KEY (rider_id) REFERENCES rider (id),
    CONSTRAINT fk_dispatch_start FOREIGN KEY (start_position) REFERENCES warehouse (id),
    CONSTRAINT fk_dispatch_end FOREIGN KEY (end_position) REFERENCES warehouse (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- 6. Status audit trail (designed by member1; not yet wired into Java)
-- ---------------------------------------------------------------------
CREATE TABLE order_status_log (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id   BIGINT      NOT NULL,
    old_status VARCHAR(32),
    new_status VARCHAR(32) NOT NULL,
    changed_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_order_history (order_id, changed_at, id),
    CONSTRAINT fk_history_order FOREIGN KEY (order_id) REFERENCES delivery_order (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- 7. Errand extension (designed by member1; not yet wired into Java)
-- ---------------------------------------------------------------------
CREATE TABLE errand_order_detail (
    order_id               BIGINT      NOT NULL PRIMARY KEY,
    errand_type            VARCHAR(20) NOT NULL,
    pickup_note            VARCHAR(255),
    verification_code_hash VARCHAR(128),
    verified_at            DATETIME,
    CONSTRAINT fk_errand_detail_order FOREIGN KEY (order_id) REFERENCES delivery_order (id),
    CONSTRAINT ck_errand_type CHECK (errand_type IN ('BUY', 'DELIVER', 'PICKUP'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- 8. Last-mile courier (home <-> station)
-- ---------------------------------------------------------------------
CREATE TABLE courier (
    id                 BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    phone              VARCHAR(20)  NOT NULL,
    name               VARCHAR(50),
    password           VARCHAR(100) NOT NULL COMMENT 'BCrypt hash',
    status             VARCHAR(32)  NOT NULL DEFAULT 'free',
    rating             DECIMAL(3,2) NOT NULL DEFAULT 3.00,
    station_id         BIGINT       NOT NULL,
    current_longitude  DECIMAL(10,7),
    current_latitude   DECIMAL(10,7),
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_courier_phone UNIQUE (phone),
    CONSTRAINT fk_courier_station FOREIGN KEY (station_id) REFERENCES warehouse (id),
    CONSTRAINT ck_courier_rating CHECK (rating BETWEEN 0 AND 5),
    KEY idx_courier_station (station_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE courier_task (
    id           BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    courier_id   BIGINT      NOT NULL,
    order_id     BIGINT      NOT NULL,
    task_type    VARCHAR(32) NOT NULL COMMENT 'PICKUP_FROM_HOME / DELIVER_TO_HOME',
    from_address VARCHAR(255),
    to_address   VARCHAR(255),
    status       VARCHAR(32) NOT NULL DEFAULT 'DISPATCHED',
    created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finish_time  DATETIME,
    KEY idx_task_courier (courier_id, status),
    KEY idx_task_order (order_id),
    CONSTRAINT fk_task_courier FOREIGN KEY (courier_id) REFERENCES courier (id),
    CONSTRAINT fk_task_order FOREIGN KEY (order_id) REFERENCES delivery_order (id),
    CONSTRAINT ck_task_type CHECK (task_type IN ('PICKUP_FROM_HOME', 'DELIVER_TO_HOME'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
