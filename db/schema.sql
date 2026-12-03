-- Run against an empty MySQL 8 database selected by the client.
CREATE TABLE warehouse (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(225) NOT NULL,
    longitude DECIMAL(10,7),
    latitude DECIMAL(10,7),
    level INT NOT NULL,
    parent_id BIGINT,
    CONSTRAINT uk_warehouse_name UNIQUE (name),
    CONSTRAINT fk_warehouse_parent FOREIGN KEY (parent_id) REFERENCES warehouse (id),
    CONSTRAINT ck_warehouse_level CHECK (level BETWEEN 1 AND 3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE app_user (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    phone VARCHAR(20) NOT NULL,
    nickname VARCHAR(50),
    password VARCHAR(100) NOT NULL COMMENT 'BCrypt hash',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_app_user_phone UNIQUE (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rider (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    phone VARCHAR(20) NOT NULL,
    name VARCHAR(50),
    password VARCHAR(100) NOT NULL COMMENT 'BCrypt hash',
    status VARCHAR(20) NOT NULL DEFAULT 'free',
    rating DECIMAL(3,2) NOT NULL DEFAULT 3.00,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    position_id BIGINT NOT NULL,
    CONSTRAINT uk_rider_phone UNIQUE (phone),
    CONSTRAINT fk_rider_position FOREIGN KEY (position_id) REFERENCES warehouse (id),
    CONSTRAINT ck_rider_rating CHECK (rating BETWEEN 0 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE delivery_order (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    business_type VARCHAR(20) NOT NULL,
    pickup_address VARCHAR(255) NOT NULL,
    delivery_address VARCHAR(255) NOT NULL,
    item_desc VARCHAR(255),
    weight_kg DECIMAL(8,2),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    rider_id BIGINT,
    expected_fee DECIMAL(10,2),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    route VARCHAR(1000),
    nf_route VARCHAR(1000),
    current_position BIGINT,
    next_position BIGINT,
    KEY idx_delivery_order_status (status),
    CONSTRAINT fk_delivery_order_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT fk_delivery_order_rider FOREIGN KEY (rider_id) REFERENCES rider (id),
    CONSTRAINT fk_delivery_order_current FOREIGN KEY (current_position) REFERENCES warehouse (id),
    CONSTRAINT fk_delivery_order_next FOREIGN KEY (next_position) REFERENCES warehouse (id),
    CONSTRAINT ck_delivery_order_type CHECK (business_type IN ('LOGISTICS', 'ERRAND', '0', '1'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE dispatch_record (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    rider_id BIGINT NOT NULL,
    orders VARCHAR(1000) NOT NULL COMMENT 'Legacy CSV consumed by batch dispatch',
    start_position BIGINT NOT NULL,
    end_position BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finish_time DATETIME,
    CONSTRAINT fk_dispatch_rider FOREIGN KEY (rider_id) REFERENCES rider (id),
    CONSTRAINT fk_dispatch_start FOREIGN KEY (start_position) REFERENCES warehouse (id),
    CONSTRAINT fk_dispatch_end FOREIGN KEY (end_position) REFERENCES warehouse (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE order_status_log (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    old_status VARCHAR(20),
    new_status VARCHAR(20) NOT NULL,
    changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_order_history (order_id, changed_at, id),
    CONSTRAINT fk_order_history_order FOREIGN KEY (order_id) REFERENCES delivery_order (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE errand_order_detail (
    order_id BIGINT NOT NULL PRIMARY KEY,
    errand_type VARCHAR(20) NOT NULL,
    pickup_note VARCHAR(255),
    verification_code_hash VARCHAR(128),
    verified_at DATETIME,
    CONSTRAINT fk_errand_detail_order FOREIGN KEY (order_id) REFERENCES delivery_order (id),
    CONSTRAINT ck_errand_type CHECK (errand_type IN ('BUY', 'DELIVER', 'PICKUP'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
