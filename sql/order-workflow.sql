-- MySQL migration. Apply once, after the team's base schema.
-- delivery_order.id must be a signed BIGINT, as mapped by DeliveryOrder.
ALTER TABLE delivery_order
    MODIFY COLUMN status VARCHAR(32) NOT NULL,
    ADD COLUMN errand_type VARCHAR(16) NULL,
    ADD COLUMN pickup_code VARCHAR(255) NULL,
    ADD COLUMN verify_code VARCHAR(4) NULL;

CREATE TABLE order_status_log (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    from_status VARCHAR(32) NULL,
    to_status VARCHAR(32) NOT NULL,
    changed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_order_status_log_order_id (order_id, id),
    CONSTRAINT fk_order_status_log_order
        FOREIGN KEY (order_id) REFERENCES delivery_order(id)
) ENGINE=InnoDB;

DELIMITER $$

CREATE TRIGGER delivery_order_status_after_insert
AFTER INSERT ON delivery_order
FOR EACH ROW
BEGIN
    IF COALESCE(
        (NEW.business_type = '0' AND NEW.status = 'WAITING_PICKUP_COURIER')
        OR (NEW.business_type = '1' AND NEW.status = 'ERRAND_PENDING'), FALSE
    ) = FALSE THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid initial delivery order status';
    END IF;

    INSERT INTO order_status_log (order_id, from_status, to_status)
    VALUES (NEW.id, NULL, NEW.status);
END$$

CREATE TRIGGER delivery_order_status_after_update
AFTER UPDATE ON delivery_order
FOR EACH ROW
BEGIN
    IF NOT (OLD.business_type <=> NEW.business_type) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Delivery order business type cannot change';
    END IF;

    IF NOT (OLD.status <=> NEW.status) THEN
        IF COALESCE(
            (NEW.business_type = '0' AND (
                (OLD.status = 'WAITING_PICKUP_COURIER' AND NEW.status = 'PICKING_UP')
                OR (OLD.status = 'PICKING_UP' AND NEW.status IN (
                    'AT_PICKUP_STATION', 'PENDING', 'WAITING_DELIVERY_COURIER'))
                OR (OLD.status = 'AT_PICKUP_STATION' AND NEW.status IN (
                    'PENDING', 'WAITING_DELIVERY_COURIER'))
                OR (OLD.status = 'PENDING' AND NEW.status = 'ACCEPTED')
                OR (OLD.status = 'ACCEPTED' AND NEW.status IN ('PENDING', 'WAITING_DELIVERY_COURIER'))
                OR (OLD.status = 'WAITING_DELIVERY_COURIER' AND NEW.status = 'DELIVERING')
                OR (OLD.status = 'DELIVERING' AND NEW.status = 'DELIVERED')
            ))
            OR (NEW.business_type = '1' AND (
                (OLD.status = 'ERRAND_PENDING' AND NEW.status = 'ERRAND_ACCEPTED')
                OR (OLD.status = 'ERRAND_ACCEPTED' AND NEW.status = 'ERRAND_IN_TRANSIT')
                OR (OLD.status = 'ERRAND_IN_TRANSIT' AND NEW.status = 'DELIVERED')
            )), FALSE
        ) = FALSE THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid delivery order status transition';
        END IF;

        INSERT INTO order_status_log (order_id, from_status, to_status)
        VALUES (NEW.id, OLD.status, NEW.status);
    END IF;
END$$

DELIMITER ;
